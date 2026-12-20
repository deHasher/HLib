@file:Suppress("VulnerableLibrariesLocal", "UnstableApiUsage", "HasPlatformType")

import com.github.spotbugs.snom.SpotBugsTask
import org.gradle.api.plugins.quality.Checkstyle
import org.gradle.api.plugins.quality.CheckstyleExtension
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    id("java")
    id("checkstyle")
    id("com.github.spotbugs")
    id("com.gradleup.shadow")
}

java {
	toolchain.languageVersion.set(JavaLanguageVersion.of(providers.gradleProperty("java_version_build").get().toInt()))
	sourceCompatibility = JavaVersion.toVersion(providers.gradleProperty("java_version_target").get())
	targetCompatibility = sourceCompatibility
}

tasks.register<Jar>("velocityCompileJar") {
	description = "Подготовка Velocity для компиляции Bukkit без встроенной Adventure"
	archiveFileName.set("Velocity-compile.jar")
	destinationDirectory.set(layout.buildDirectory.dir("dependencies"))
	from(zipTree(layout.projectDirectory.file("libs/Velocity.jar"))) {
		exclude("net/kyori/**", "META-INF/versions/**/net/kyori/**")
		exclude("META-INF/MANIFEST.MF", "META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA")
		exclude("module-info.class", "META-INF/versions/**/module-info.class")
	}
	includeEmptyDirs = false
	manifest.attributes("Multi-Release" to "true")
}

repositories {
    mavenLocal()
    gradlePluginPortal()
    mavenCentral()
    maven("https://maven.fabricmc.net")                                         // Fabric.
    maven("https://repo.papermc.io/repository/maven-public/")                   // Paper.
    maven("https://maven.enginehub.org/repo/")                                  // WorldGuard.
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")     // Bukkit. (Если Paper недоступен)
    maven("https://oss.sonatype.org/content/repositories/snapshots/")           // Bungee.
    maven("https://jitpack.io/")                                                // GitHub.
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/") // PlaceholderAPI.
    maven("https://mvn.lib.co.nz/public")                                       // LibsDisguises.
    maven("https://repo1.maven.org/maven2/")                                    // LuckPerms.
    maven("https://repo.codemc.io/repository/maven-public/")                    // NBT-API.
    maven("https://repo.plasmoverse.com/releases")                              // PlasmoVoice.
}

configurations.configureEach {
	exclude(group = "org.bukkit", module = "bukkit")
	exclude(group = "org.spigotmc", module = "spigot-api")
}

val platformApi = configurations.dependencyScope("platformApi")
val lombok = configurations.dependencyScope("lombok")
val mockitoAgent = configurations.create("mockitoAgent") {
	isCanBeConsumed = false
	isTransitive = false
}

configurations {
	compileOnly { extendsFrom(platformApi.get(), lombok.get()) }
	annotationProcessor { extendsFrom(lombok.get()) }
	testCompileOnly { extendsFrom(lombok.get()) }
	testImplementation { extendsFrom(platformApi.get(), mockitoAgent) }
}

dependencies {
	platformApi(platform("net.kyori:adventure-bom:${providers.gradleProperty("dependency_version_adventure").get()}"))
	platformApi("io.papermc.paper:paper-api:${providers.gradleProperty("dependency_version_bukkit").get()}")
	lombok("org.projectlombok:lombok:${providers.gradleProperty("dependency_version_lombok").get()}")
	mockitoAgent("org.mockito:mockito-core:${providers.gradleProperty("dependency_version_mockito").get()}")
	testImplementation(platform("org.junit:junit-bom:${providers.gradleProperty("dependency_version_junit").get()}"))
	testImplementation("org.junit.jupiter:junit-jupiter-api")
	testImplementation("org.junit.jupiter:junit-jupiter-params")
	testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
	testImplementation("com.velocitypowered:velocity-api:${providers.gradleProperty("dependency_version_velocity").get()}") {
		isTransitive = false
	}

	compileOnly("net.kyori:adventure-text-minimessage")
    compileOnly("me.clip:placeholderapi:${providers.gradleProperty("dependency_version_placeholderapi").get()}")
	compileOnly("su.plo.voice.api:server:${providers.gradleProperty("dependency_version_plasmovoice").get()}")
    compileOnly("net.luckperms:api:${providers.gradleProperty("dependency_version_luckperms").get()}")
    compileOnly("org.apache.logging.log4j:log4j-core:${providers.gradleProperty("dependency_version_log4j").get()}")
    compileOnly("me.libraryaddict.disguises:libsdisguises:${providers.gradleProperty("dependency_version_libsdisguises").get()}")
    compileOnly("me.lucko:spark-api:${providers.gradleProperty("dependency_version_spark").get()}")
    compileOnly("com.github.MilkBowl:VaultAPI:${providers.gradleProperty("dependency_version_vault").get()}")
	compileOnly("com.sk89q.worldedit:worldedit-bukkit:${providers.gradleProperty("dependency_version_worldedit").get()}")
    compileOnly("com.sk89q.worldguard:worldguard-bukkit:${providers.gradleProperty("dependency_version_worldguard").get()}")
    compileOnly("org.slf4j:slf4j-nop:${providers.gradleProperty("dependency_version_slf4j").get()}")

    // Плагины, которые легче импортировать вручную, чем пытаться подгрузить их репозиторий.
	compileOnly(files(tasks.named("velocityCompileJar")))
    compileOnly(files("libs/UltimateTimber.jar"))
    compileOnly(files("libs/CMILib.jar"))
    compileOnly(files("libs/TAB.jar"))
    compileOnly(files("libs/emotecraft.jar"))
	compileOnly("com.github.retrooper:packetevents-spigot:${providers.gradleProperty("dependency_version_packetevents").get()}")

    // Это слитые платные плагины с сайтов по типу black-minecraft.
    // Не используйте их для собственной безопасности, они нужны ТОЛЬКО для компиляции проекта.
    compileOnly(files("libs/CMI-LEAKED.jar"))
    compileOnly(files("libs/MobFarmManager-LEAKED.jar"))
    compileOnly(files("libs/BotSentry-LEAKED.jar"))
    compileOnly(files("libs/Nexo-LEAKED.jar"))

    // Аннотации.
    annotationProcessor("com.velocitypowered:velocity-api:${providers.gradleProperty("dependency_version_velocity").get()}")

    // Библиотеки, которые идут в .jar файл.
    implementation("org.apache.commons:commons-pool2:${providers.gradleProperty("dependency_version_apache_commons").get()}")
    implementation("redis.clients:jedis:${providers.gradleProperty("dependency_version_redis").get()}")
    implementation("com.zaxxer:HikariCP:${providers.gradleProperty("dependency_version_hikaricp").get()}")
    implementation("com.google.code.gson:gson:${providers.gradleProperty("dependency_version_gson").get()}")
    implementation("org.yaml:snakeyaml:${providers.gradleProperty("dependency_version_snakeyaml").get()}")
    implementation("com.mysql:mysql-connector-j:${providers.gradleProperty("dependency_version_mysql").get()}")
    implementation("org.mariadb.jdbc:mariadb-java-client:${providers.gradleProperty("dependency_version_mariadb").get()}")
    implementation("com.maxmind.geoip2:geoip2:${providers.gradleProperty("dependency_version_geoip2").get()}")
    implementation("com.maxmind.db:maxmind-db:${providers.gradleProperty("dependency_version_maxmind").get()}")
	implementation("org.apache.httpcomponents.client5:httpclient5:${providers.gradleProperty("dependency_version_httpclient").get()}")
    implementation("de.tr7zw:item-nbt-api:${providers.gradleProperty("dependency_version_itemnbt").get()}")
    implementation("dnsjava:dnsjava:${providers.gradleProperty("dependency_version_dns").get()}")
    implementation("org.gagravarr:vorbis-java-core:${providers.gradleProperty("dependency_version_vorbis").get()}")
	implementation("org.commonmark:commonmark:${providers.gradleProperty("dependency_version_commonmark").get()}")
	implementation("org.commonmark:commonmark-ext-gfm-strikethrough:${providers.gradleProperty("dependency_version_commonmark").get()}")
	implementation("org.commonmark:commonmark-ext-gfm-tables:${providers.gradleProperty("dependency_version_commonmark").get()}")
	implementation("org.commonmark:commonmark-ext-task-list-items:${providers.gradleProperty("dependency_version_commonmark").get()}")
	implementation("org.commonmark:commonmark-ext-footnotes:${providers.gradleProperty("dependency_version_commonmark").get()}")
}

extensions.configure<CheckstyleExtension> {
	toolVersion = providers.gradleProperty("gradle_version_checkstyle").get()
	config = rootProject.resources.text.fromFile(rootProject.file("config/checkstyle/checkstyle.xml"))
	maxErrors = 0
	maxWarnings = 0
}

tasks.withType<Checkstyle>().configureEach {
	minHeapSize.set("64m")
	maxHeapSize.set("512m")
	javaLauncher.set(javaToolchains.launcherFor {
		languageVersion.set(JavaLanguageVersion.of(providers.gradleProperty("java_version_checkstyle").get().toInt()))
	})
}

val spotbugsAuxiliary = configurations.create("spotbugsAuxiliary") {
	isCanBeConsumed = false
	isCanBeResolved = true
}
dependencies.add(spotbugsAuxiliary.name, "org.jetbrains.kotlin:kotlin-stdlib:${providers.gradleProperty("dependency_version_kotlin").get()}@jar")

val spotbugsReport = layout.buildDirectory.file("reports/spotbugs/main/spotbugs.html")
tasks.withType<SpotBugsTask>().configureEach {
	maxHeapSize.set("2g")
	jvmArgs.add("-Xms128m")
}
tasks.withType<SpotBugsTask>().matching { it.name == "spotbugsMain" }.configureEach {
	excludeFilter.set(rootProject.layout.projectDirectory.file("config/spotbugs/suppressions.xml"))
	reports.create("html") {
		required.set(true)
		outputLocation.set(spotbugsReport)
		setStylesheet("fancy-hist.xsl")
	}
}
pluginManager.withPlugin("java") {
	tasks.named<SpotBugsTask>("spotbugsMain") {
		auxClassPaths.from(spotbugsAuxiliary)
	}
	tasks.named<SpotBugsTask>("spotbugsTest") {
		reports.create("html") {
			required.set(true)
			outputLocation.set(layout.buildDirectory.file("reports/spotbugs/test/spotbugs.html"))
			setStylesheet("fancy-hist.xsl")
		}
	}
}


val tokenizedJavaDir: Provider<Directory> = layout.buildDirectory.dir("generated/sources/tokenized/java")
val generateTokenizedJava = tasks.register("generateTokenizedJava") {
    description = "Замена переменных"
    val inDir = layout.projectDirectory.dir("src/main/java")
    val outDir = tokenizedJavaDir

    val props = providers.gradlePropertiesPrefixedBy("").get()

    inputs.dir(inDir)
    inputs.properties(props)
    outputs.dir(outDir)

    doLast {
        val dollar = providers.gradleProperty("dollar").get()
        val inRoot = inDir.asFile
        val outRoot = outDir.get().asFile

        if (outRoot.exists()) outRoot.deleteRecursively()
        outRoot.mkdirs()

        inRoot.walkTopDown().forEach { f ->
            if (!f.isFile) return@forEach
            if (!f.name.endsWith(".java")) return@forEach

            val rel = f.relativeTo(inRoot).path
            val target = File(outRoot, rel)
            target.parentFile.mkdirs()

            var text = f.readText(Charsets.UTF_8)
            for ((k, v) in props) {
                text = text.replace(dollar + "{${k}}", v)
            }
            target.writeText(text, Charsets.UTF_8)
        }
    }
}

val hCorePluginsDirectory = file("C:/Users/deHasher/Desktop/Development/deHasher/Java/HCore/plugins")
val shadowJarTask = tasks.named<ShadowJar>("shadowJar")

val copyShadowJarToHCorePlugins = tasks.register<Copy>("copyShadowJarToHCorePlugins") {
	description = "Копирование HLib.jar в каталог с HCore"
	from(shadowJarTask.flatMap { it.archiveFile })
	into(hCorePluginsDirectory)

	onlyIf {
		hCorePluginsDirectory.isDirectory
	}
}

tasks {
	test {
		useJUnitPlatform()
		jvmArgs("-Xshare:off")
		jvmArgumentProviders.add(CommandLineArgumentProvider { listOf("-javaagent:${mockitoAgent.singleFile}") })
	}

    shadowJar {
        isZip64 = true
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
        archiveFileName.set(project.providers.gradleProperty("lib_name").get() + ".jar")
        destinationDirectory.set(file("$rootDir/result/"))

		filesMatching("META-INF/services/**") {
			duplicatesStrategy = DuplicatesStrategy.INCLUDE
		}
		mergeServiceFiles()

        dependencies {
            include(dependency("redis.clients:.*"))
			include(dependency("redis.clients.authentication:.*"))
			include(dependency("org.json:.*"))
            include(dependency("org.apache.commons:.*"))
            include(dependency("com.zaxxer:.*"))
            include(dependency("com.google.code.gson:.*"))
            include(dependency("org.yaml:.*"))
            include(dependency("com.mysql:.*"))
			include(dependency("com.google.protobuf:.*"))
            include(dependency("org.mariadb.jdbc:.*"))
            include(dependency("com.maxmind.geoip2:.*"))
            include(dependency("com.maxmind.db:.*"))
			include(dependency("com.fasterxml.jackson.core:.*"))
			include(dependency("com.fasterxml.jackson.datatype:.*"))
			include(dependency("org.apache.httpcomponents.client5:.*"))
			include(dependency("org.apache.httpcomponents.core5:.*"))
            include(dependency("de.tr7zw:.*"))
            include(dependency("dnsjava:.*"))
            include(dependency("org.gagravarr:.*"))
			include(dependency("org.commonmark:.*"))
        }

        relocate("de.tr7zw.changeme.nbtapi", project.providers.gradleProperty("lib_path").get() + ".shaded.nbt")
	    finalizedBy(copyShadowJarToHCorePlugins)
    }

    processResources {
        val props = providers.gradlePropertiesPrefixedBy("").get()

        inputs.properties(props)
        expand(props)
    }

	named<JavaCompile>("compileJava") {
		dependsOn(generateTokenizedJava)
		source = fileTree(tokenizedJavaDir)
		options.release.set(providers.gradleProperty("java_version_target").get().toInt())
		options.compilerArgs.add("-Xlint:deprecation")
	}

    build {
        dependsOn(shadowJar)
    }
}