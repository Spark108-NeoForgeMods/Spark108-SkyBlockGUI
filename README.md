# Spark108-SkyBlockGUI 1.1.0

Русский GUI-аддон для Skyblock Builder под NeoForge 1.21.1. Добавляет создание острова, список островов, настройки команды, приглашения, заявки на вступление, управление участниками и точками появления, а также административное управление всеми островами.

Экран создания получает настроенные в Skyblock Builder шаблоны и показывает выбранный остров как вращаемую трёхмерную модель. Если в шаблоне предусмотрено несколько палитр, игрок может выбрать нужный вариант.

## Зависимости

- Minecraft 1.21.1 и NeoForge 21.1.248
- [Skyblock Builder](https://github.com/ChaoticTrials/SkyblockBuilder) 21.1.36
- [LibX](https://github.com/ModdingX/LibX) 1.21.1-6.0.9 или новее
- [LuckPerms](https://luckperms.net/) 5.4 или новее на сервере
- [Spark108-Fixes](https://github.com/Spark108-NeoForgeMods/Spark108-Fixes) 1.1.0 или новее на сервере
- [Infiniverse](https://www.curseforge.com/minecraft/mc-mods/infiniverse) 2.0.1.0 на сервере при раздельных измерениях островов

Установите интерфейс на клиент и сервер. Откройте его клавишей `.` или командой `/skyblock gui` либо `/sky gui`.

## Права LuckPerms

| Узел | Возможность |
| --- | --- |
| `ru.spark108.skyblockgui.open` | Открытие и синхронизация интерфейса |
| `ru.spark108.skyblockgui.create` | Создание острова и загрузка предпросмотра |
| `ru.spark108.skyblockgui.teleport.home` | Телепортация на свой остров |
| `ru.spark108.skyblockgui.teleport.spawn` | Телепортация на серверный спавн |
| `ru.spark108.skyblockgui.teleport.visit` | Посещение открытых чужих островов |
| `ru.spark108.skyblockgui.teleport.cross-dimensions` | Телепортация через GUI из других измерений |
| `ru.spark108.skyblockgui.team.settings` | Изменение настроек посещений и заявок |
| `ru.spark108.skyblockgui.team.invites` | Отправка и обработка приглашений |
| `ru.spark108.skyblockgui.team.join-requests` | Отправка и обработка заявок на вступление |
| `ru.spark108.skyblockgui.team.members` | Исключение участников со своего острова |
| `ru.spark108.skyblockgui.team.leave` | Выход со своего острова |
| `ru.spark108.skyblockgui.team.delete` | Удаление своего острова с подтверждением |
| `ru.spark108.skyblockgui.team.spawns` | Управление точками появления |
| `ru.spark108.skyblockgui.admin` | Управление и удаление всех островов, посещение закрытых островов и обход ограничений |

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

Создание и телепортация выполняются штатными средствами Skyblock Builder. При `dimensionPerTeam.enabled = true` каждый остров использует собственное измерение Infiniverse. Изменять точки появления можно только находясь в измерении выбранного острова. При удалении острова Spark108-Fixes сначала возвращает игроков на спавн и сохраняет их позиции. Выгрузка начинается после освобождения чанков.

## Сборка

Понадобятся JDK 21 и соседний каталог `Spark108-Fixes`. Сначала выполните `gradlew.bat build` в нём, затем ту же команду в каталоге интерфейса. Готовый файл появится в `build/libs/Spark108-SkyBlockGUI-1.1.0.jar`. Путь к внутреннему JAR с API можно указать параметром `-Pspark108FixesJar=путь/к/spark108fixes.jar`.

## Происхождение

Проект основан на [Sky GUIs от ChaoticTrials и MelanX](https://github.com/ChaoticTrials/SkyGUIs/tree/2c87036) и сохраняет [лицензию Apache 2.0](LICENSE). В версии Spark108 изменены интерфейс, сетевые обработчики, управление правами и удаление островов.
