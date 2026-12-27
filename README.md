# Spark108-SkyBlockGUI 1.2.1

Русский GUI-аддон для [Spark108] SkyBlock под NeoForge 1.21.1. Добавляет создание острова, список островов, настройки команды, приглашения, заявки на вступление, управление участниками и точками появления, а также административное управление всеми островами.

Экран создания получает настроенные в [Spark108] SkyBlock шаблоны и показывает выбранный остров как вращаемую трёхмерную модель. Если в шаблоне предусмотрено несколько палитр, игрок может выбрать нужный вариант.

## Зависимости

- Minecraft 1.21.1 и NeoForge 21.1.248
- [[Spark108] SkyBlock](https://github.com/Spark108-NeoForgeMods/Spark108-Skyblock) 1.1.1
- [LibX](https://github.com/ModdingX/LibX) 1.21.1-6.0.9 или новее
- [LuckPerms](https://luckperms.net/) 5.4 или новее на сервере
- [Infiniverse](https://www.curseforge.com/minecraft/mc-mods/infiniverse) 2.0.1.0 на сервере при раздельных измерениях островов

Установите интерфейс на клиент и сервер. Откройте его клавишей `.` или командой `/skyblock gui` либо `/sky gui`.

## Управление островом

Откройте список островов и нажмите на имя своей команды.

- **Территория** показывает владельца, центр, радиус строительства, площадь, границы по X и Z, купленный радиус и срок разбора построек при уменьшении территории. Кнопки вызывают команды показа границ и проверки лимитов блоков.
- **Защита** позволяет владельцу настроить PvP, взрывы, поведение мобов, огонь, приглашения от участников и права гостей и доверенных игроков. Участники могут посмотреть правила.
- **Доступ** позволяет владельцу добавить игрока по имени или UUID в доверенные или в чёрный список, отозвать доступ и выселить гостей. Чтобы передать остров, выберите участника и подтвердите передачу.

Доверенные могут посещать закрытый остров. Заблокированный игрок не может использовать приглашение и подать заявку. Владелец перед выходом из команды должен передать остров или удалить его. Сервер проверяет роль и права при каждом изменении. Правила защиты и расчёт размеров выполняет основной мод.

При изменении защиты и доступа меню передаёт серверу UUID выбранного острова. Переключатели показывают подтверждённое сервером значение. Повторная доставка одного запроса сохраняет выбранную настройку. При отказе меню показывает причину.

## Права LuckPerms

| Узел | Возможность |
| --- | --- |
| `ru.spark108.skyblockgui.open` | Открытие и синхронизация интерфейса |
| `ru.spark108.skyblockgui.create` | Создание острова и загрузка предпросмотра |
| `ru.spark108.skyblockgui.teleport.home` | Телепортация на свой остров |
| `ru.spark108.skyblockgui.teleport.spawn` | Телепортация на серверный спавн |
| `ru.spark108.skyblockgui.teleport.visit` | Посещение открытых чужих островов |
| `ru.spark108.skyblockgui.teleport.cross-dimensions` | Телепортация через GUI из других измерений |
| `ru.spark108.skyblockgui.team.settings` | Управление посещениями, заявками и защитой своего острова владельцем |
| `ru.spark108.skyblockgui.team.invites` | Обработка приглашений. Отправлять их могут владелец и участники при разрешении владельца |
| `ru.spark108.skyblockgui.team.join-requests` | Отправка заявок и их обработка владельцем |
| `ru.spark108.skyblockgui.team.members` | Исключение участников владельцем |
| `ru.spark108.skyblockgui.team.leave` | Выход со своего острова |
| `ru.spark108.skyblockgui.team.delete` | Удаление острова владельцем с подтверждением |
| `ru.spark108.skyblockgui.team.spawns` | Управление точками появления владельцем |
| `ru.spark108.skyblockgui.admin` | Администрирование команд, удаление островов и обход ограничений GUI |
| `ru.spark108.skyblock.admin.bypass` | Посещение закрытых островов администратором в дополнение к правам GUI |

Следующие команды выдают права обычным игрокам.

```text
/lp group default permission set ru.spark108.skyblockgui.open true
/lp group default permission set ru.spark108.skyblockgui.create true
/lp group default permission set ru.spark108.skyblockgui.teleport.home true
/lp group default permission set ru.spark108.skyblockgui.teleport.spawn true
/lp group default permission set ru.spark108.skyblockgui.teleport.visit true
/lp group default permission set ru.spark108.skyblockgui.teleport.cross-dimensions true
/lp group default permission set ru.spark108.skyblockgui.team.settings true
/lp group default permission set ru.spark108.skyblockgui.team.invites true
/lp group default permission set ru.spark108.skyblockgui.team.join-requests true
/lp group default permission set ru.spark108.skyblockgui.team.members true
/lp group default permission set ru.spark108.skyblockgui.team.leave true
/lp group default permission set ru.spark108.skyblockgui.team.delete true
/lp group default permission set ru.spark108.skyblockgui.team.spawns true
```

Администраторам можно выдать `ru.spark108.skyblockgui.*`. Сервер проверяет каждое действие, а клиент использует маску прав для отображения доступных кнопок.

## Отдельные измерения островов

Создание и телепортация выполняются штатными средствами [Spark108] SkyBlock. При `DimensionPerTeam.enabled = true` каждый остров использует собственное измерение Infiniverse. Изменять точки появления можно только находясь в измерении выбранного острова. При удалении острова [Spark108] SkyBlock сначала возвращает игроков на спавн и сохраняет их позиции. Выгрузка начинается после освобождения чанков.

## Сборка

Понадобятся JDK 21 и собранный соседний проект `Spark108-Skyblock`. Выполните `gradlew.bat build` сначала в нём, затем в каталоге интерфейса. Готовый файл появится в `build/libs/Spark108-SkyBlockGUI-1.2.1.jar`. Путь к JAR основного мода можно задать параметром `-Pspark108SkyblockJar=путь/к/файлу.jar`.
