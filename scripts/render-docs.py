import argparse
import re
import sys
from pathlib import Path


PROJECT_DIR = Path(__file__).resolve().parents[1]
TOKEN_PATTERN = re.compile(r"\{\{([^{}\r\n]*)\}\}")
JAVA_TYPE = re.compile(r"^(?:(?:public|final|abstract|sealed|non-sealed|strictfp)\s+)*(?:class|interface|enum|record)\s+\w+", re.MULTILINE)


def unescape_property(value):
	result = []
	index = 0
	while index < len(value):
		character = value[index]
		if character != "\\":
			result.append(character)
			index += 1
			continue
		index += 1
		if index == len(value):
			break
		character = value[index]
		if character == "u":
			digits = value[index + 1:index + 5]
			if len(digits) != 4 or not re.fullmatch(r"[0-9a-fA-F]{4}", digits):
				raise ValueError("Invalid Unicode escape in gradle.properties")
			result.append(chr(int(digits, 16)))
			index += 5
			continue
		result.append({"t": "\t", "r": "\r", "n": "\n", "f": "\f"}.get(character, character))
		index += 1
	return "".join(result)


def read_properties(path):
	properties = {}
	pending = None
	for line in path.read_text(encoding="utf-8-sig").splitlines():
		line = line.lstrip(" \t\f")
		if pending is None and (not line or line.startswith(("#", "!"))):
			continue
		line = (pending or "") + line
		backslashes = len(line) - len(line.rstrip("\\"))
		if backslashes % 2:
			pending = line[:-1]
			continue
		pending = None
		key_end = len(line)
		escaped = False
		for index, character in enumerate(line):
			if not escaped and character in "=: \t\f":
				key_end = index
				break
			escaped = character == "\\" and not escaped
		value = line[key_end:].lstrip(" \t\f")
		if value.startswith(("=", ":")):
			value = value[1:].lstrip(" \t\f")
		properties[unescape_property(line[:key_end])] = unescape_property(value)
	if pending is not None:
		raise ValueError("Unterminated continuation in gradle.properties")
	return properties


def format_table(lines, path, start):
	rows = []
	for number, line in enumerate(lines, start):
		if not line.endswith("|"):
			raise ValueError(f"{path}:{number}: missing closing | in table")
		row = [cell.strip() for cell in re.split(r"(?<!\\)\|", line[1:-1])]
		if rows and len(row) != len(rows[0]):
			raise ValueError(f"{path}:{number}: expected {len(rows[0])} columns, got {len(row)}")
		rows.append(row)
	if len(rows) < 2 or not all(re.fullmatch(r":?-{3,}:?", cell) for cell in rows[1]):
		raise ValueError(f"{path}:{start + 1}: invalid Markdown table separator")

	separators = rows.pop(1)
	widths = [max(3, max(map(len, column))) for column in zip(*rows)]
	result = ["| " + " | ".join(cell.ljust(width) for cell, width in zip(row, widths)) + " |" for row in rows]
	dividers = []
	for marker, width in zip(separators, widths):
		left = ":" if marker.startswith(":") else ""
		right = ":" if marker.endswith(":") else ""
		dividers.append(left + "-" * (width + 2 - len(left) - len(right)) + right)
	result.insert(1, "|" + "|".join(dividers) + "|")
	return result


def format_markdown(text, path, *, check=False):
	lines = text.split("\n")
	index = 0
	while index < len(lines):
		start = index
		line = lines[index]
		index += 1
		fence = re.match(r"^ {0,3}(`{3,}|~{3,})(.*)", line)
		if fence:
			marker, language = fence.groups()
			closing = re.compile(r" {0,3}" + marker + marker[0] + r"*[ \t]*")
			while index < len(lines) and not closing.fullmatch(lines[index]):
				index += 1
			if index == len(lines):
				raise ValueError(f"{path}:{start + 1}: unclosed code block")
			if check and language.strip().lower() == "java":
				code = "\n".join(lines[start + 1:index])
				if not JAVA_TYPE.search(code):
					raise ValueError(f"{path}:{start + 1}: wrap Java statements in a method inside a type or use inline code")
			index += 1
		elif line.startswith("|"):
			while index < len(lines) and lines[index].startswith("|"):
				index += 1
			table = format_table(lines[start:index], path, start + 1)
			if check and lines[start:index] != table:
				raise ValueError(f"{path}:{start + 1}: align this table with --format-tables")
			lines[start:index] = table
	return "\n".join(lines)


def render_template(path, properties):
	def replace_token(match):
		key = match.group(1).strip()
		if key not in properties:
			raise ValueError(f"Unknown property {{{{{key}}}}} in {path}")
		return properties[key]

	source = path.read_text(encoding="utf-8-sig").rstrip("\r\n")
	format_markdown(source, path, check=True)
	rendered = TOKEN_PATTERN.sub(replace_token, source)
	if rendered != source:
		rendered = format_markdown(rendered, path)
	return rendered.encode("utf-8")


def main(argv=None, project_dir=PROJECT_DIR):
	parser = argparse.ArgumentParser(description="Render GitHub Wiki pages using gradle.properties.")
	parser.add_argument("--check", action="store_true", help="Validate Wiki templates without writing files.")
	parser.add_argument("--format-tables", action="store_true", help="Align tables in the Wiki source files without expanding Gradle properties.")
	parser.add_argument("--wiki-dir", type=Path, help="Wiki destination; defaults to build/wiki in the project.")
	parser.add_argument("--property", dest="property_name", help="Print one Gradle property without rendering documentation.")
	args = parser.parse_args(argv)
	if args.format_tables and (args.check or args.wiki_dir is not None or args.property_name is not None):
		parser.error("--format-tables cannot be combined with other options")
	if args.property_name is not None and (args.check or args.wiki_dir is not None):
		parser.error("--property cannot be combined with --check or --wiki-dir")
	try:
		properties = read_properties(project_dir / "gradle.properties")
		if args.property_name is not None:
			if args.property_name not in properties:
				raise ValueError(f"Unknown Gradle property: {args.property_name}")
			print(properties[args.property_name])
			return 0
		wiki_source = project_dir / "docs" / "wiki"
		wiki_templates = sorted(wiki_source.rglob("*.md"))
		if not wiki_templates:
			raise ValueError(f"No Wiki templates found in {wiki_source}")
		if args.format_tables:
			changes = {}
			for path in wiki_templates:
				source = path.read_text(encoding="utf-8")
				formatted = format_markdown(source, path)
				if formatted != source:
					changes[path] = formatted
			for path, content in changes.items():
				path.write_bytes(content.encode("utf-8"))
			print(f"Aligned tables in {len(changes)} Wiki pages.")
			return 0
		wiki_destination = args.wiki_dir if args.wiki_dir is not None else project_dir / "build" / "wiki"
		rendered = {
			wiki_destination / template.relative_to(wiki_source): render_template(template, properties)
			for template in wiki_templates
		}
		if args.check:
			print(f"Validated {len(rendered)} Wiki pages.")
			return 0
		for destination, content in rendered.items():
			if not destination.exists() or destination.read_bytes() != content:
				destination.parent.mkdir(parents=True, exist_ok=True)
				destination.write_bytes(content)
		print(f"Rendered {len(rendered)} Wiki pages.")
		return 0
	except (OSError, UnicodeError, ValueError) as error:
		print(f"Documentation error: {error}", file=sys.stderr)
		return 1


if __name__ == "__main__":
	raise SystemExit(main())