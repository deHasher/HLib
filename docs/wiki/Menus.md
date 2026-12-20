# Инвентарные меню

`net.dehasher.hlib.Menu` создаёт окно сундука для одного игрока на Paper. Фабрика `Menu.create(owner, player, rows, title)` принимает плагин-владелец, игрока, число рядов от 1 до 6 и заголовок. Строковый заголовок использует MiniMessage с подстановками PlaceholderAPI и тегами Nexo, готовый Adventure `Component` передаётся как есть. Слоты считаются с нуля, по девять в ряду. HLib сама регистрирует слушатель событий.

## Размер окна и позиции предметов

Для настраиваемой высоты используйте ключ `rows` и передавайте его значение третьим аргументом в `Menu.create(owner, player, rows, title)`. Один ряд содержит девять ячеек. При `rows: 4` окно занимает 36 ячеек, а индекс предмета лежит в диапазоне от 0 до 35. Нумерация идёт слева направо, начиная с верхнего ряда.

В описании кнопки храните её позиции в `slots` (например, `[13]`), материал и оформление иконки - в `material`, `name` и `lore`. YAML читает плагин-владелец. Он создаёт шаблон через `ItemBuilder.create(...)` и передаёт его в `menu.item(...)` для декора или в `menu.button(...)` вместе с действием для кнопки. Пример ниже связывает одну кнопку закрытия сразу с двумя ячейками.

## Одно меню для разных игроков

В примерах ниже `owner` имеет тип Bukkit `Plugin`, а `player` - `Player`. Методы можно вызвать из команды своего плагина в основном потоке сервера.

### Файл `ExampleMenus.java`

```java
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.ItemBuilder;
import net.dehasher.hlib.Menu;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.plugin.Plugin;
import java.util.List;

public final class ExampleMenus {
	public static boolean openHelp(Plugin owner, Player player) {
		Menu menu = Menu.create(owner, player, 3, "<dark_gray>Справка");
		menu.item(4, ItemBuilder.create(Material.BOOK).setName("<yellow>Справочник"));
		menu.button(11, ItemBuilder.create(Material.PAPER).setName("<green>Правила"),
				click -> Informer.send(click.player(), "Уважайте других игроков."));
		menu.button(List.of(15, 26), ItemBuilder.create(Material.BARRIER).setName("<red>Закрыть"),
				click -> click.menu().close(), ClickType.LEFT, ClickType.RIGHT);
		return menu.open();
	}
}
```

Из команды вызовите `ExampleMenus.openHelp(owner, player)` для игрока, который её ввёл. Один метод задаёт одинаковые слоты и действия для всех. Каждый вызов создаёт отдельное окно, а `click.player()` указывает на игрока, который нажал кнопку. Закрытие окна или перелистывание страницы одним игроком не меняет окна остальных. Чтобы открыть справку всем, кто сейчас онлайн, вызовите `owner.getServer().getOnlinePlayers().forEach(player -> ExampleMenus.openHelp(owner, player))` в основном потоке.

## Кнопки

`item` рисует декор. `button` привязывает обработчик к одному слоту или коллекции слотов. По умолчанию кнопка реагирует на обычный ЛКМ. Если передать `ClickType` явно, срабатывают только перечисленные типы. `click.type()` различает, например, `RIGHT`, `SHIFT_RIGHT` и `SWAP_OFFHAND` (F). Для `NUMBER_KEY` метод `click.hotbarButton()` возвращает индекс ячейки хотбара 0–8. `click.slot()` указывает слот верхнего окна.

В примере `item` и `button` получают `ItemBuilder` напрямую. При установке иконки меню само вызывает `build(player)`, чтобы подставить персональные значения. Оба метода также принимают готовый `ItemStack`. Каждая ячейка получает копию предмета. Иконку можно обновить и после открытия. `item(slot, icon)` и `clear(slot)` снимают предыдущее действие, повторный `button` заменяет его. Когда действие задаётся раскладкой независимо от иконки, используйте `onClick(slot, action, types...)` или передайте коллекцию слотов. Эта привязка сохраняет текущее изображение и работает также на пустой ячейке. Задавайте её после `item(...)`, если сначала рисуете фон. Для одного общего действия на свободных слотах используйте `onBackgroundClick(action, types...)`. Оно работает и на декоре, и на пустых ячейках верхнего окна. При наличии явной привязки слот принимает только её типы клика.

## Страницы

Задайте список данных и слоты в порядке заполнения. В этом примере шестой предмет появляется на второй странице. Обработчик замыкает сам выбранный предмет. Кнопки навигации и индикатор занимают отдельные слоты.

### Файл `CatalogMenu.java`

```java
import net.dehasher.hlib.Informer;
import net.dehasher.hlib.ItemBuilder;
import net.dehasher.hlib.Menu;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import java.util.List;

public final class CatalogMenu {
	public static boolean openCatalog(Plugin owner, Player player, List<ItemStack> items) {
		Menu menu = Menu.create(owner, player, 3, "<dark_gray>Каталог");
		menu.pagination(items, List.of(10, 11, 12, 13, 14), (slot, item) ->
				menu.button(slot, item, click -> Informer.send(click.player(), item.getType().name())))
			.previous(18, ItemBuilder.create(Material.ARROW).setName("<yellow>Назад"))
			.next(26, ItemBuilder.create(Material.ARROW).setName("<yellow>Вперёд"))
			.onPage(page -> menu.item(22, ItemBuilder.create(Material.PAPER)
					.setName("<white>Страница " + (page.getIndex() + 1) + "/" + page.getPageCount())))
			.show(0);
		return menu.open();
	}
}
```

- `show(0)` рисует первую страницу. При выходе за границы выбирается ближайшая доступная. У пустого списка одна пустая страница. На границах стрелка остаётся видимой как декор.
- `previous` и `next` можно вызвать несколько раз для разных слотов и передать им нужные типы кликов. Слоты содержимого должны быть уникальны и помещаться в окно. Для навигации зарезервируйте другие ячейки.
- Листание очищает прежние иконки и привязки в слотах содержимого. Окно остаётся открытым, затем вызывается `onPage`. Через `getIndex()`, `getPageCount()`, `hasPrevious()` и `hasNext()` можно обновлять счётчик и оформление стрелок на границах.
- Сохраните возвращённый `MenuPage<T>`, если данные могут измениться. `page.refresh(updatedItems)` заменяет снимок списка и перерисовывает текущую страницу. Если после удаления элементов она исчезла, откроется последняя доступная.

## Клики и жизненный цикл

Вызывайте API из основного потока. HLib отменяет перемещения предметов в открытом меню, включая нижний инвентарь, Shift-клики, обмен с хотбаром, сбор двойным кликом и перетаскивание. Обработчик вызывается только для подходящей кнопки верхнего окна. По умолчанию слушатель работает на `HIGHEST` и пропускает уже отменённые события. При совместной работе с другими плагинами `earlyClicks()` переключает клики и drag на `LOWEST`, а `normalClicks()` - на `NORMAL`. Вызов `acceptCancelledClicks()` разрешает обработать подходящую кнопку даже после внешней отмены клика. Перемещение предмета остаётся заблокированным. Чтобы разрешить перетаскивание целиком внутри нижнего инвентаря, вызовите `allowPlayerInventoryDrag()`. Drag с хотя бы одной ячейкой верхнего окна будет отменён.

Действие кнопки выполняется на следующем тике. Поэтому в нём можно открыть другое меню или вызвать `click.menu().close()`. Пока действие в очереди, меню принимает один клик. Перед вызовом HLib проверяет игрока, владельца, текущее окно и привязку слота. На время длительной операции вызовите `menu.setButtonsEnabled(false)`. Это отключает кнопки и снимает ожидающий клик, сохраняя блокировку перемещений. В основном потоке после завершения операции проверьте `menu.isOpen()` и верните `setButtonsEnabled(true)`. За взаимное исключение операций одного игрока между разными окнами отвечает потребитель. [Событие клика Paper](https://jd.papermc.io/paper/1.21.11/org/bukkit/event/inventory/InventoryClickEvent.html)

`open()` возвращает `true`, если игрок действительно видит окно. При отмене открытия другим плагином можно повторить попытку. По умолчанию после закрытия для следующей сессии создаётся новый `Menu`. Для анимации, которая должна повторно открыть тот же инвентарь игроку, включите `reopenable()` до первого открытия. Повторный `open()` после обычного закрытия сохраняет иконки и привязки. Клик из предыдущего открытия отбрасывается. Перед обновлением интерфейса из асинхронного результата вернитесь через `Scheduler.Bukkit.doSync(...)` и проверьте `menu.isOpen()`.

`menu.onClose(reason -> ...)` вызывает обработчик один раз на закрытие каждого активного окна и передаёт `InventoryCloseEvent.Reason`. Используйте его для очистки состояния. Открытие нового окна из этого обработчика перенесите на следующий тик с проверкой подключения игрока и актуальности перехода. `Menu.closeAll(owner)` подходит для ручной перезагрузки конфигурации. При отключении плагина-владельца или HLib библиотека закрывает его открытые меню и снимает обработчики. Освобождайте ресурсы плагина также в его собственном `onDisable()`. [Событие закрытия Paper](https://jd.papermc.io/paper/1.21.11/org/bukkit/event/inventory/InventoryCloseEvent.html)