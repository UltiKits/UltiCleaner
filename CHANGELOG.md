# Changelog

All notable changes to this project are documented in this file.
Format based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

本文件记录本项目的所有重要更改，格式基于 [Keep a Changelog](https://keepachangelog.com/en/1.1.0/)。

## [4.0.1] - 2026-12-25

UltiCleaner 4.0.1 requires UltiTools-API 7.8.0 or later. If you upgrade from a version before 4.0.0, first read the
changelog sections released after your version, in this order: [2.0.0](https://github.com/UltiKits/UltiCleaner/blob/v4.0.1/CHANGELOG.md#200---2026-10-21),
[3.0.0](https://github.com/UltiKits/UltiCleaner/blob/v4.0.1/CHANGELOG.md#300---2026-12-07),
[4.0.0](https://github.com/UltiKits/UltiCleaner/blob/v4.0.1/CHANGELOG.md#400---2026-12-24).

UltiCleaner 4.0.1 需要 UltiTools-API 7.8.0 或更高版本。如果从 4.0.0 之前的版本升级，请先按以下顺序阅读你当前版本之后
各版的更新日志：[2.0.0](https://github.com/UltiKits/UltiCleaner/blob/v4.0.1/CHANGELOG.md#200---2026-10-21)、
[3.0.0](https://github.com/UltiKits/UltiCleaner/blob/v4.0.1/CHANGELOG.md#300---2026-12-07)、
[4.0.0](https://github.com/UltiKits/UltiCleaner/blob/v4.0.1/CHANGELOG.md#400---2026-12-24)。

### Changed

- Protection added while a cleanup runs also covers the items and mobs it has not removed yet. This applies to every
  list and protection setting, `item.whitelist`, `item.ignore-named` and `item.ignore-recent` included, which
  4.0.0 checked only at the start. Protection removed while a cleanup runs applies from the next cleanup.
- 清理进行中新加的保护，对尚未移除的物品和生物立即生效。这适用于所有名单和保护设置，包括 4.0.0 只在开始时检查的
  `item.whitelist`、`item.ignore-named` 和 `item.ignore-recent`。清理进行中取消的保护，从下一次清理开始生效。

### Fixed

- `item.whitelist`, `entity.types` and `worlds.blacklist` edited in the panel now apply without a reload. Before,
  cleanup kept the old lists until `/ul reload UltiCleaner` or a restart and could remove items you had just
  protected (UltiKits/UltiCleaner#74).
- 在面板中修改的 `item.whitelist`、`entity.types` 和 `worlds.blacklist` 现在无需重载即可生效。之前在执行
  `/ul reload UltiCleaner` 或重启前仍使用旧名单，可能清掉刚加入保护的物品（UltiKits/UltiCleaner#74）。
- An empty `messages.*` value such as `warn: ''` now means the built-in text, as the comment in `config/cleaner.yml`
  says. Before, it stopped the module from loading (UltiKits/UltiCleaner#75).
- `messages.*` 的值为空文本（如 `warn: ''`）时，现在与 `config/cleaner.yml` 中的注释一致，使用内置文案。之前这会导致
  模块无法加载（UltiKits/UltiCleaner#75）。
- `/clean status` shows "Scheduled item cleanup: Off" or "Scheduled entity cleanup: Off" when `item.enabled` or
  `entity.enabled` is `false`, instead of a countdown that never moves (UltiKits/UltiCleaner#77).
- `item.enabled` 或 `entity.enabled` 为 `false` 时，`/clean status` 显示「定时物品清理: 已关闭」或「定时实体清理: 已关闭」，
  不再显示不会变化的倒计时（UltiKits/UltiCleaner#77）。

### Documentation

- Corrected the 4.0.0 entry for `entity.whitelist-persistent`: only mobs marked persistent are spared.
  A villager or cow without that mark is still removed when its type is in `entity.types` (UltiKits/UltiCleaner#76).
- 更正 4.0.0 中 `entity.whitelist-persistent` 的说明：只有被标记为持久化的生物才不会被清理。没有该标记的村民或牛，
  只要其类型列在 `entity.types` 中，仍会被清理（UltiKits/UltiCleaner#76）。

## [4.0.0] - 2026-12-24

### Added

- `entity.whitelist-persistent` in `config/cleaner.yml`, `true` by default, also when an existing file does not have
  it. **Entity cleanup now spares mobs marked persistent** (`getRemoveWhenFarAway()` is `false`), including mobs
  made persistent by picking up gear, so it can remove fewer mobs than 3.0.0 did. Other vanilla despawn exemptions
  may still allow cleanup: a villager or cow without that mark is removed when its type is in `entity.types`. Set it
  to `false` to clean persistent mobs as before.
- `config/cleaner.yml` 新增 `entity.whitelist-persistent`，默认为 `true`，已有文件中没有该项时也一样。**实体清理现在
  不再清理被标记为持久化的生物**（`getRemoveWhenFarAway()` 为 `false`），包括因捡起装备而持久化的生物，因此清理的
  生物可能比 3.0.0 少。其他原版自然消失豁免不一定能阻止清理：没有该标记的村民或牛，只要其类型列在 `entity.types`
  中，仍会被清理。如需像以前一样清理持久化的生物，请设为 `false`。

### Changed

- UltiCleaner now requires UltiTools-API 7.8.0 or later and declares `api-version: 780`. Upgrade UltiTools
  before replacing the module JAR; an older framework refuses to load it.
- 本模块现在需要 UltiTools-API 7.8.0 或更高版本，并声明 `api-version: 780`。更换模块 JAR 前请先升级 UltiTools；
  更早的框架会拒绝加载它。

### Fixed

- Mobs and items are checked again just before they are removed. A mob that was named, leashed or tamed while it
  waited its turn is spared, and so are mobs and items that moved into a blacklisted world. 3.0.0 checked them only
  when the cleanup started and could delete them.
- 生物和物品在移除前会再检查一次。排队等待期间被命名、拴住或驯服的生物，以及进入黑名单世界的生物和物品，都不再被清理。
  3.0.0 只在清理开始时检查，可能误删它们。
- Generated comments in `config/cleaner.yml` now follow `fallback-language` even when you have inserted a note
  between the comment and its key. This removes the known limitation listed under 3.0.0; your note is kept.
- 即使在生成注释与配置键之间插入了备注，`config/cleaner.yml` 中的生成注释现在也会随 `fallback-language` 更新，
  备注保持不变。3.0.0 中列出的对应已知限制不再存在。

### Documentation

- Added [why UltiCleaner does not unload idle chunks](docs/idle-chunk-unloading.md): a new measurement on
  Paper 26.3, and what to check before the feature is ever brought back (UltiKits/UltiCleaner#27).
- 新增[不卸载闲置区块的原因](docs/idle-chunk-unloading.md)：Paper 26.3 上的新测量，以及恢复该功能前必须核对的事项
  （UltiKits/UltiCleaner#27）。
- The README example for sparing the items of one world now works. The old one checked `event.getWorld()`, which is
  empty when all worlds are cleaned together. It also says when `/clean all` fires each `CleanCompleteEvent`.
- README 中「保留某个世界的物品」的示例现在可用。旧示例检查 `event.getWorld()`，而一次清理所有世界时它为空。README 还
  写明了 `/clean all` 何时触发各个 `CleanCompleteEvent`。

## [3.0.0] - 2026-12-07

### Changed

- UltiCleaner now targets UltiTools-API 7.1.0 and runs on Paper 26.3 with Java 25. Tasks are owned by
  the module and cancelled when it unloads. Back up before upgrading: UltiTools item data written by
  7.x is not readable by 6.x; UltiCleaner itself does not store item data.
- `/upm uninstall UltiCleaner` now takes effect at the next restart. Queuing the uninstall does not
  interrupt a cleanup batch in progress.
- The seven default broadcasts are no longer written in the server's language into `cleaner.yml`,
  superseding UltiKits/UltiCleaner#17. An omitted value or exact historical English or Chinese default
  uses the message catalogue instead. With `language: auto`, the same broadcast can reach English
  and Chinese players in their own languages; console uses `fallback-language`. See `messages/reference/`
  for defaults, or set your own text in the matching `messages.*` key in `config/cleaner.yml` to pin it
  for all recipients. Custom values still accept `&` color codes and the old `{…}` arguments.
- Old `lang/` overrides are not imported. Follow the [mapping table](docs/migration-6x-to-7x.md) to copy
  customized text into `plugins/UltiTools/pluginConfig/UltiCleaner/messages/<locale>.yml` with MiniMessage
  syntax, then run `/ul reload UltiCleaner`.

### Fixed

- Direct server console commands `clean items`, `clean entities` and `clean all` now receive each
  applicable completion or cancellation message as well as the start line. Empty item cleanup replies
  with a count of 0; entity cleanup still sends no completion when nothing was removed. Player
  broadcasts are preserved without an extra direct reply to a player sender (UltiKits/UltiCleaner#52).
- 在服务器直接控制台执行 `clean items`、`clean entities` 或 `clean all` 时，现在除了开始提示，还会收到对应的
  完成或取消消息。没有物品可清理时回复数量 0；没有移除实体时仍不发实体完成消息。在线玩家广播保持不变，
  不会向玩家命令发送者额外再回复一次（UltiKits/UltiCleaner#52）。

### Known Limitations / 已知限制

- UltiTools-API 7.1.0 only updates generated `cleaner.yml` comments immediately above their keys.
  A note inserted between a generated comment and its key prevents that entry's comment from following
  `fallback-language`. Place your note above the generated comment to keep both the note and automatic updates.
- UltiTools-API 7.1.0 只更新 `cleaner.yml` 中紧贴键上方的生成注释。若在注释与键之间插入备注，
  该条注释不会随 `fallback-language` 更新。将备注写在生成注释上方，即可保留备注且不影响更新。

## [2.0.0] - 2026-10-21

### Added

- On startup, and again on every `/ul reload`, this module now checks your own `config/cleaner.yml`
  for keys this version no longer reads and logs one warning per leftover, naming the module, the
  file and the key, and saying where the setting went. Deleting a key from the module stops a
  *fresh* file being written with it but does nothing to the file you already have — the framework
  only ever writes a default for a key that is missing — so without this warning an edited value
  would simply stop meaning anything, silently. The keys checked for are `messages.prefix`,
  `chunk.enabled`, `chunk.max-distance`, `chunk.batch-size` and `chunk.timeout`; delete them from
  the file to silence it.
- 本模块现在会在启动时、以及每次 `/ul reload` 时检查你自己的 `config/cleaner.yml` 中是否仍存在本版本
  不再读取的配置项，并为每个残留键各记一条警告，点明模块、文件与键名，并说明该设置改去哪里。
  从模块中删除一个键，只会让**新生成**的文件里不再有它，对你已有的文件没有任何影响——框架只为**缺失**的键
  写入默认值——因此若没有这条警告，一个被改过的值会就此悄无声息地失效。当前检查的键为 `messages.prefix`、
  `chunk.enabled`、`chunk.max-distance`、`chunk.batch-size`、`chunk.timeout`；把它们从文件中删除即可不再提示。

### Changed

- This version requires UltiTools 6.3.0 or later and declares `api-version: 630` in `plugin.yml`
  (the released 1.0.0 declared `620`). An older framework now refuses the module before its start-up runs,
  with a warning that the UltiTools version is outdated; the refusal names the module by its `plugin.yml`
  `name:`, here `UltiCleaner` (UltiKits/UltiTools-Reborn#544). Upgrade UltiTools to 6.3.0 or later before
  replacing this module's JAR.
- 本版本需要 UltiTools 6.3.0 或更高版本，并在 `plugin.yml` 中声明 `api-version: 630`（已发布的 1.0.0 声明为 `620`）。
  更早的框架现在会在模块的启动逻辑运行之前拒绝加载它，并给出 UltiTools 版本过旧的警告；拒绝信息按 `plugin.yml` 的
  `name:` 指明模块，此处为 `UltiCleaner`（UltiKits/UltiTools-Reborn#544）。更换模块 JAR 前请先将 UltiTools 升级到 6.3.0 或更高版本。
- `plugin.yml` now declares `identify-string: ulticleaner`, the key of this module's entry in the
  UltiCloud catalogue. The framework's update check and `/upm update` skip a module that does not
  declare it, so this module now takes part in both: a later published version carrying the same key
  is reported at startup and can be installed with `/upm update` (UltiKits/UltiTools-Reborn#474).
- `plugin.yml` 现在声明 `identify-string: ulticleaner`，即本模块在 UltiCloud 模块目录中的条目键。框架的更新检查和
  `/upm update` 会跳过未声明该键的模块，因此本模块现在会参与两者：带有同一键的更高发布版本会在启动时提示，
  并可用 `/upm update` 安装（UltiKits/UltiTools-Reborn#474）。
- Message settings in `config/cleaner.yml` — the seven broadcast messages (`messages.warn`,
  `messages.entity-warn`, `messages.item-cleaned`, `messages.entity-cleaned`, `messages.smart-triggered`,
  `messages.clean-progress`, `messages.clean-cancelled`) — are written in the server's language when the
  module starts, and the file is what the module broadcasts (for example `messages.item-cleaned:
  '&a[Cleaner] &fCleaned &e{COUNT} &fground items!'` under `language: en`); previously they were fixed
  Chinese text, so `language: en` had no effect on any cleanup broadcast. A setting that is still built-in
  text — in any language, or a default an earlier version shipped — follows `language`: it is rewritten
  when the module starts or after `/ul reload`. A setting you edited is kept. To keep a built-in text but
  stop it following `language`, change at least one character (UltiKits/UltiCleaner#17). The text written is this module's built-in text: edit these settings in `config/cleaner.yml`; an edit of the extracted
  language file does not change them (earlier versions never read them from the language file either).
- `config/cleaner.yml` 中的消息设置——七条广播消息（`messages.warn`、`messages.entity-warn`、`messages.item-cleaned`、
  `messages.entity-cleaned`、`messages.smart-triggered`、`messages.clean-progress`、`messages.clean-cancelled`）——
  在模块启动时按服务器语言写入，文件内容即模块广播的内容；此前它们是写死的中文，`language: en` 对任何清理广播都不起作用。
  仍为内置文本（任一语言的内置文本，或旧版本的出厂默认值）的设置会跟随 `language`：模块启动或执行 `/ul reload` 后改写为
  当前语言的文本。你改过的设置保持不变。若想保留内置文本又不让它跟随语言，请至少改动一个字符（UltiKits/UltiCleaner#17）。写入的是本模块的内置文本：请在 `config/cleaner.yml` 中修改这些设置；修改已解压的语言文件不会改变它们（旧版本同样从不从语言文件读取它们）。

### Fixed

- The comments above the keys of `config/cleaner.yml` now come from the module's language files: a
  server set to `language: en` writes English comments on a fresh install (earlier versions wrote
  Chinese-only comments in every language). The comments the framework wrote on these 33 keys, the Chinese
  ones earlier versions wrote included, switch to the server's language at the next start, and after you
  change `language` and run a bare `/ul reload`; a comment you wrote yourself is kept as you wrote it
  (UltiKits/UltiTools-Reborn#611). On `/ul reload` this module writes `config/cleaner.yml` only to re-render a
  broadcast message that still holds built-in text in another language, as every message does after a
  `language` change. That write changes only those message lines: a value the framework could not read (for
  example `interval: 3O0`), a key you deleted and your own comments stay as you left them
  (UltiKits/UltiTools-Reborn#611). A reload that finds no such message and no framework comment in another
  language writes nothing to the file, which is the usual case when `language` did not change
  (UltiKits/UltiCleaner#33).
- `config/cleaner.yml` 中各配置项上方的注释现在取自模块的语言文件：`language: en` 的服务器全新安装时写入英文注释
  （此前所有语言下都写入纯中文注释）。框架在这 33 项上写下的注释（包括旧版本写下的中文注释）会在下次启动时、以及你修改
  `language` 并执行不带参数的 `/ul reload` 后切换为服务器语言；你自己写的注释保持原样（UltiKits/UltiTools-Reborn#611）。
  `/ul reload` 时本模块只为一件事写入 `config/cleaner.yml`：把仍为另一种语言内置文本的广播消息改写为当前语言（修改 `language` 后
  所有这样的消息都会被改写）。
  这次写入只改动这些消息所在的行：框架无法读取的值（例如 `interval: 3O0`）、你删除的键以及你自己的注释都保持原样
  （UltiKits/UltiTools-Reborn#611）。如果重载时既没有这样的消息、也没有另一种语言的框架注释，则不会写入该文件——未修改
  `language` 时通常如此（UltiKits/UltiCleaner#33）。
- `item.whitelist` entries are now read the way the server reads a material name, so a lower-case
  entry such as `diamond` protects diamonds. An entry that names no material (for example a typo) is
  ignored and named in a console warning at start-up and on `/ul reload`; before, it was accepted
  silently and protected nothing.
- `item.whitelist` 中的条目现在按服务器解析材料名的方式读取，因此 `diamond` 这样的小写条目也能保护钻石。不是材料名的
  条目（例如拼写错误）会被忽略，并在启动和 `/ul reload` 时于控制台警告中点名；此前它会被静默接受，却不保护任何物品。

- `/upm uninstall UltiCleaner` now stops a cleanup that is still removing items or entities. The
  batch task belonged to the UltiTools plugin, so it kept deleting entities for a module that had
  already been unloaded until it reached the end of its list. A cleanup stopped this way broadcasts
  nothing (UltiKits/UltiCleaner#26).
- `/upm uninstall UltiCleaner` 现在会停止仍在移除物品或实体的清理。此前分批任务属于 UltiTools 插件，模块卸载后它仍会
  继续删除实体，直到处理完整个列表。以这种方式停止的清理不会发出任何广播（UltiKits/UltiCleaner#26）。

- Countdown warnings before a scheduled cleanup ("Ground items will be cleaned in T seconds!" and the
  entity line) are broadcast again. Earlier framework versions read each `item.warn-times` / `entity.warn-times`
  entry from `config/cleaner.yml` as text, and the module compared it with a number, so no warning was
  ever sent once the file existed. Each entry is now read as a whole number of seconds, including a number
  an older file stored as text. An entry that cannot be read as one (for example `abc` or `2.5`) is skipped
  with a console warning naming the key, the entry's position and its value, and the other entries are used.
  A list that is empty, or in which no entry could be read, is not used: the default
  `[60, 30, 10, 5, 3, 2, 1]` applies and start-up and every `/ul reload` log a warning naming the key and
  the default; before, such a list silently switched every countdown warning off (UltiKits/UltiCleaner#22,
  UltiKits/UltiCleaner#34).
- 定时清理前的倒计时警告（「地面物品将在 T 秒后清理！」及实体那一行）恢复广播。此前的框架把 `config/cleaner.yml` 中
  `item.warn-times` / `entity.warn-times` 的每一项读成文本，而模块拿它与数字比较，所以文件存在后从未发出过任何警告。
  现在每一项都按整数秒读取，旧文件中以文本形式保存的数字也一样。读不成整数的项（例如 `abc` 或 `2.5`）会被跳过，
  并在控制台记一条警告，写明键名、该项的位置与原值，其余项照常使用。列表为空、或其中没有任何一项能读成整数时，该列表不予采用，改用默认值
  `[60, 30, 10, 5, 3, 2, 1]`，并在启动和每次 `/ul reload` 时记一条警告，写明键名与默认值；此前这样的列表会让所有倒计时
  警告悄无声息地失效（UltiKits/UltiCleaner#22、UltiKits/UltiCleaner#34）。

- `entity.types: []` in `config/cleaner.yml` no longer switches entity cleanup off without a word. The
  framework's `@NotEmpty` now covers lists, so an empty `entity.types` runs on the declared default types
  (`ZOMBIE`, `SKELETON`, `CREEPER`, `SPIDER`, `CAVE_SPIDER`, `ENDERMAN`, `WITCH`, `SLIME`, `PHANTOM`) with one
  warning from the framework naming the key, the empty value and the default; the file is not changed. The
  two `warn-times` lists keep this module's own empty-list warning. A list that holds only names that are no
  entity type is not empty: each unknown name is warned about and nothing is cleaned
  (UltiKits/UltiCleaner#34).
- `config/cleaner.yml` 中的 `entity.types: []` 不再悄无声息地关闭实体清理。框架的 `@NotEmpty` 现已覆盖列表，
  因此空的 `entity.types` 改用声明的默认类型（`ZOMBIE`、`SKELETON`、`CREEPER`、`SPIDER`、`CAVE_SPIDER`、`ENDERMAN`、
  `WITCH`、`SLIME`、`PHANTOM`），并由框架记一条警告，写明键名、空值与默认值；文件不被改动。两个 `warn-times` 列表保留本模块自己的
  空列表警告。只包含非实体类型名称的列表不算空：每个未知名称都会被警告，且不清理任何实体（UltiKits/UltiCleaner#34）。

- The warning about a key this version no longer reads now prints the configuration file's path exactly
  as it is. A path containing `{KEY}` or `{REASON}` was rewritten by the placeholders filled after it.
- 关于本版本已不再读取的配置键的警告，现在会原样打印配置文件路径。此前路径中若含有 `{KEY}` 或 `{REASON}`，
  会被随后填入的占位符改写。

- For plugin authors: `/clean all` now fires one `CleanCompleteEvent` of type `ALL` after both of its
  halves have finished, with the combined count and trigger `MANUAL`. A half that starts a non-empty,
  non-cancelled cleanup still fires its own `ITEMS` or `ENTITIES` event first, as before; an empty,
  cancelled or already-running half does not fire that component event and contributes 0 to the `ALL`
  total. `CleanType.ALL` was declared but never fired
  (UltiKits/UltiCleaner#16).
- 面向插件作者：`/clean all` 现在会在两半都完成后触发一次类型为 `ALL` 的 `CleanCompleteEvent`，计数为两者之和、
  触发方式为 `MANUAL`。开始执行非空且未被取消的清理的那一半仍会像以前一样先触发自己的 `ITEMS` 或 `ENTITIES` 事件；
  列表为空、被取消或因该类清理已在进行中而跳过的那一半不触发该分项事件，且对 `ALL` 总数的贡献为 0。
  `CleanType.ALL` 此前只声明、从未被触发（UltiKits/UltiCleaner#16）。

- `/clean all` now removes entities as well as ground items. The item cleanup and the entity cleanup
  shared one "cleaning in progress" flag, so an entity cleanup started in the same tick as an item
  cleanup was skipped without a message while `/clean all` still reported the entities as started.
  The same collision dropped the mob cleanup when smart cleanup exceeded both thresholds at once, and
  dropped one of the two scheduled cleanups whenever their countdowns reached zero in the same second.
  Each cleanup now has its own flag; `/clean items`, `/clean entities` and `/clean all` still refuse
  while any cleanup is running (UltiKits/UltiCleaner#15).
- `/clean all` 现在会同时清理实体和地面物品。此前物品清理与实体清理共用同一个「清理进行中」标记，与物品清理
  在同一 tick 开始的实体清理会被静默跳过，而 `/clean all` 仍报告这些实体已开始清理。同一冲突也会让智能清理在
  两个阈值同时超出时漏掉生物清理，并在两个定时倒计时同一秒归零时漏掉其中一个。现在两种清理各有自己的标记；
  任一清理进行中时，`/clean items`、`/clean entities` 与 `/clean all` 仍会拒绝执行（UltiKits/UltiCleaner#15）。

- `language: en` now applies to everything `/clean` prints (the started, in-progress, `check`,
  `status` and help lines) and to the command description, which were fixed Chinese text in every
  language although the language files already held English text for most of them
  (UltiKits/UltiCleaner#17). `language: zh` now also applies to the console lines that were fixed
  English text: the detected-server and TPS-monitor start-up lines, an unknown entity type in
  `entity.types`, the TPS band shown by `/clean check` and `/clean status` (`Normal`, `Low`,
  `Critical`), and the warning about a key this version no longer reads. Their English wording is
  unchanged.
- `language: en` 现在对 `/clean` 打印的全部内容（开始清理、清理进行中、`check`、`status` 与帮助）以及命令描述生效；
  这些内容原先在任何语言下都是写死的中文，而语言文件中其实已有其中大部分的英文文本（UltiKits/UltiCleaner#17）。
  `language: zh` 现在也对原先写死为英文的控制台日志生效：检测到的服务端与 TPS 监控启动行、`entity.types` 中的未知实体类型、
  `/clean check` 与 `/clean status` 显示的 TPS 档位（`Normal`、`Low`、`Critical`），以及本版本不再读取的配置键的警告。英文措辞保持不变。

- `/ul reload UltiCleaner` (and a bare `/ul reload`) now re-reads `config/cleaner.yml` and
  refreshes the module's language files before the module rebuilds the cleaner service's caches and
  resets its cleanup countdowns. Previously this module replaced the framework's reload method, so
  the file was never re-read and an edited value such as `item.interval` did not take effect until a
  restart (UltiKits/UltiCleaner#14).
- After `/upm uninstall UltiCleaner`, the module's `/clean` command is now really removed.
  Previously this module replaced the framework's unload method with one that only logged a line, so
  the command stayed active until the server restarted (UltiKits/UltiCleaner#14).
- `/ul reload UltiCleaner`（以及不带参数的 `/ul reload`）现在会先重新读取 `config/cleaner.yml` 并刷新本模块的
  语言文件，再由本模块重建清理服务的缓存并重置清理倒计时。此前本模块替换了框架的重载方法，该文件从不会被
  重新读取，修改 `item.interval` 等配置要到重启后才生效（UltiKits/UltiCleaner#14）。
- 执行 `/upm uninstall UltiCleaner` 后，本模块的 `/clean` 命令现在会被真正移除。此前本模块用一个只打印
  日志的方法替换了框架的卸载方法，因此该命令会一直保持生效，直到服务器重启（UltiKits/UltiCleaner#14）。

- `/clean status` now names the TPS threshold reduction actually configured in
  `tps.low-reduction` and `tps.critical-reduction`. Previously the warning line printed a fixed
  "30%" and "50%" whatever those keys were set to, so an operator who had raised either one was
  shown a number the module was not applying (UltiKits/UltiCleaner#21).
- `/clean status` 现在会显示 `tps.low-reduction`、`tps.critical-reduction` 中实际配置的 TPS 阈值降低百分比。
  此前那行警告无论这两个键被改成什么，都固定显示「30%」和「50%」，因此调高过任一项的运维看到的是一个
  模块并未在使用的数字（UltiKits/UltiCleaner#21）。

### Removed

- Removed the `clear` alias of `/clean`. It took over vanilla's `/clear` command, so `/clear <player>`
  printed this module's help instead of clearing an inventory. `/clear` is vanilla's again; use
  `/clean` or `/cleaner` for this module (UltiKits/UltiCleaner#30).
- 删除了 `/clean` 的别名 `clear`。它接管了原版的 `/clear` 命令，导致 `/clear <玩家>` 只显示本模块的帮助、不会清空背包。
  现在 `/clear` 重新归原版所有；本模块请使用 `/clean` 或 `/cleaner`（UltiKits/UltiCleaner#30）。

- For plugin authors: removed `CleanCompleteEvent.CleanType.CHUNKS`. Nothing could fire it once the
  chunk-unload feature was removed, so a listener's `CHUNKS` branch could never run. A plugin that
  names the constant must drop that branch before it compiles against this version
  (UltiKits/UltiCleaner#16).
- 面向插件作者：删除了 `CleanCompleteEvent.CleanType.CHUNKS`。区块卸载功能删除后已没有任何代码能触发它，监听器里的
  `CHUNKS` 分支永远不会执行。引用了这个常量的插件需删掉该分支，才能基于本版本编译（UltiKits/UltiCleaner#16）。

- Five language-file entries that no code ever displayed were removed from `lang/en.yml` and
  `lang/zh.yml`: `smart_clean_items`, `smart_clean_mobs`, `clean_complete`, `tps_low_warning` and
  `tps_critical_warning`. No message changes; a copy of them in an already-extracted language file
  is simply not read.
- 从 `lang/en.yml` 与 `lang/zh.yml` 中删除了五个从未被任何代码显示的条目：`smart_clean_items`、`smart_clean_mobs`、
  `clean_complete`、`tps_low_warning`、`tps_critical_warning`。任何消息都不受影响；已解压的语言文件中的副本只是不再被读取。

- Removed the module's own "UltiCleaner has been disabled!" console line and its
  `cleaner_disabled` language key. The unload override that printed it did no other work, so it
  was deleted rather than moved to the new unload hook.
- **Removed the chunk-unloading feature entirely.** The server engine already unloads idle chunks
  by itself, so this feature could only ever reach the chunks the server deliberately keeps
  resident. Measured with no players online, three worlds held 147 loaded chunks — exactly the
  49-chunk spawn-keep area of each — and the module's own gate rejected all 147. The deprecated
  platform check the gate was built on says the same thing in its own words: chunks "will not be
  loaded for more than 1 tick unless they are in use". Removing the feature is not a rejection of
  it; `UltiKits/UltiCleaner#27` records the measurements and the conditions for bringing it back
  (UltiKits/UltiCleaner#23, UltiKits/UltiCleaner#20). What went, item by item:
  - the command `/clean chunks`, which no longer exists and now prints the usual unknown-format
    help instead;
  - the scheduled chunk-unload task that ran every 30 seconds;
  - the configuration keys `chunk.enabled`, `chunk.max-distance`, `chunk.batch-size` and
    `chunk.timeout` in `config/cleaner.yml` — these four keys still sit in your existing file and
    are now ignored (the module logs one warning per leftover key at startup);
  - the `PreChunkUnloadEvent` extension point, which only this feature ever fired;
  - the "unloadable chunks" line of `/clean check`, and the `chunk_unloaded`, `cmd_help_chunks`
    and `stats_chunks_unloadable` language keys.
  `/clean check`'s "loaded chunks" line stays: it is a plain server statistic, not a readout of
  this feature.
- Removed the configuration key `messages.prefix` from `config/cleaner.yml`. No code ever read it, so
  no message was ever prefixed from it and nothing you see changes. The prefix in a cleanup broadcast
  is part of that broadcast's own text — the seven other `messages.*` keys in the same file, each
  still read from the configuration and each carrying its own tag (`[Cleaner]` in the English
  built-in text, `[清理]` in the Chinese) — so to change a prefix, edit the message it belongs to.
  Those broadcasts now follow the server's `language` setting, as described under Changed above
  (UltiKits/UltiCleaner#17). The removed key stays in your existing file and is now ignored; the
  module logs one warning about it at startup (UltiKits/UltiCleaner#18).
- 移除了本模块自身的"UltiCleaner 已禁用！"控制台日志行及其 `cleaner_disabled` 语言键；
  打印该行的卸载覆写方法没有其他工作，因此直接删除，而非迁移到新的卸载钩子。
- **完整移除区块卸载功能。** 服务端引擎本身已经会卸载闲置区块，因此这个功能唯一够得着的，恰好是服务端
  刻意保留的那些区块。实测零玩家在线时三个世界共 147 个已加载区块，正好是每个世界 49 个出生点保留区块，
  而本模块的判定门把这 147 个全部拒绝。该判定门所依赖的那个已弃用平台接口，其自身说明也是同一句话：
  「除非区块在被使用，否则不会被加载超过 1 tick」。**移除不等于否决该功能**：测量结果与「何时把它补回来」
  的条件记录在 `UltiKits/UltiCleaner#27`（UltiKits/UltiCleaner#23、UltiKits/UltiCleaner#20）。逐项如下：
  - 命令 `/clean chunks` 已不存在，现在会落到未知子命令的帮助输出；
  - 每 30 秒执行一次的定时区块卸载任务；
  - `config/cleaner.yml` 中的配置项 `chunk.enabled`、`chunk.max-distance`、`chunk.batch-size`、
    `chunk.timeout` —— 这四个键仍留在你现有的配置文件里，但已不再生效（模块启动时会为每个残留键各记一条警告）；
  - 扩展点 `PreChunkUnloadEvent`，此前只有这个功能会触发它；
  - `/clean check` 的「可卸载区块」一行，以及 `chunk_unloaded`、`cmd_help_chunks`、
    `stats_chunks_unloadable` 三个语言键。
  `/clean check` 的「已加载区块」一行保留：它是一项普通的服务器统计数字，不是该功能的读数。
- 移除了 `config/cleaner.yml` 中的配置项 `messages.prefix`。此前没有任何代码读取它，因此从来没有任何消息
  用过它作前缀，删除它不会改变你看到的任何内容。清理广播里的前缀是那条广播自身文本的一部分——即同一文件中
  另外七个 `messages.*` 键，它们仍然从配置读取，也各自带着自己的标记（英文内置文本为 `[Cleaner]`，中文为 `[清理]`）
  ——所以要改前缀，就去改它所属的那条消息。这些广播现在会跟随服务器的 `language` 设置，见上文「Changed」一节
  （UltiKits/UltiCleaner#17）。被删除的键仍留在你现有的配置文件里，但已不再生效；模块启动时会为它记一条警告
  （UltiKits/UltiCleaner#18）。
