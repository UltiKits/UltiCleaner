# Migrate messages from UltiCleaner 2.x to 3.x

Copy customized entries from the old `lang/` files into `plugins/UltiTools/pluginConfig/UltiCleaner/messages/<locale>.yml`, using the new keys below. Convert `&` color codes to MiniMessage tags and message arguments such as `{COUNT}` to lowercase named tags such as `<count>`. Reload UltiCleaner with `/ul reload UltiCleaner`. Do not edit the generated `messages/reference/` files.

The seven settings under `messages.*` in `config/cleaner.yml` still accept legacy colors and arguments and take precedence if customized. Known old English and Chinese defaults render through the catalogue instead. They are not rewritten in the config on a language change.

| New key | Old Chinese text | Old English text |
| --- | --- | --- |
| `cleaner.cleaner.enabled` | `UltiCleaner 已启用！` | `UltiCleaner has been enabled!` |
| `cleaner.cleaner.reloaded` | `UltiCleaner 配置已重载！` | `UltiCleaner configuration has been reloaded!` |
| `cleaner.item.warn` | `&c[清理] &f地面物品将在 &e{TIME} &f秒后清理！` | `&c[Cleaner] &fGround items will be cleaned in &e{TIME} &fseconds!` |
| `cleaner.entity.warn` | `&c[清理] &f实体将在 &e{TIME} &f秒后清理！` | `&c[Cleaner] &fEntities will be cleaned in &e{TIME} &fseconds!` |
| `cleaner.item.cleaned` | `&a[清理] &f已清理 &e{COUNT} &f个地面物品！` | `&a[Cleaner] &fCleaned &e{COUNT} &fground items!` |
| `cleaner.entity.cleaned` | `&a[清理] &f已清理 &e{COUNT} &f个实体！` | `&a[Cleaner] &fCleaned &e{COUNT} &fentities!` |
| `cleaner.smart.clean.triggered` | `&e[清理] &f检测到实体数量过多，正在进行智能清理...` | `&e[Cleaner] &fDetected too many entities, initiating smart cleanup...` |
| `cleaner.clean.progress` | `&7[清理] &f清理进度: &e{CURRENT}&f/&e{TOTAL}` | `&7[Cleaner] &fCleaning progress: &e{CURRENT}&f/&e{TOTAL}` |
| `cleaner.clean.in.progress` | `&e清理正在进行中，请稍候...` | `&eCleaning in progress, please wait...` |
| `cleaner.clean.cancelled` | `&c[清理] &f清理操作被其他插件取消！` | `&c[Cleaner] &fCleanup operation was cancelled by another plugin!` |
| `cleaner.cmd.help.title` | `&6=== UltiCleaner 帮助 ===` | `&6=== UltiCleaner Help ===` |
| `cleaner.cmd.help.items` | `&e/clean items &f- 清理地面物品` | `&e/clean items &f- Clean ground items` |
| `cleaner.cmd.help.entities` | `&e/clean entities &f- 清理实体` | `&e/clean entities &f- Clean entities` |
| `cleaner.cmd.help.all` | `&e/clean all &f- 清理所有` | `&e/clean all &f- Clean everything` |
| `cleaner.cmd.help.check` | `&e/clean check &f- 查看实体统计` | `&e/clean check &f- View entity statistics` |
| `cleaner.cmd.help.status` | `&e/clean status &f- 查看清理状态` | `&e/clean status &f- View cleanup status` |
| `cleaner.status.title` | `&6=== 清理状态 ===` | `&6=== Cleanup Status ===` |
| `cleaner.status.next.item.clean` | `&e下次物品清理: &f{TIME} 秒` | `&eNext item cleanup: &f{TIME} seconds` |
| `cleaner.status.next.entity.clean` | `&e下次实体清理: &f{TIME} 秒` | `&eNext entity cleanup: &f{TIME} seconds` |
| `cleaner.status.cleaning` | `&e清理状态: &a进行中...` | `&eCleanup status: &aIn progress...` |
| `cleaner.status.idle` | `&e清理状态: &7空闲` | `&eCleanup status: &7Idle` |
| `cleaner.stats.title` | `&6=== 服务器实体统计 ===` | `&6=== Server Entity Statistics ===` |
| `cleaner.stats.items` | `&e地面物品: &f{COUNT}` | `&eGround items: &f{COUNT}` |
| `cleaner.stats.mobs` | `&e可清理生物: &f{COUNT}` | `&eCleanable mobs: &f{COUNT}` |
| `cleaner.stats.total` | `&e实体总数: &f{COUNT}` | `&eTotal entities: &f{COUNT}` |
| `cleaner.stats.chunks.loaded` | `&e已加载区块: &f{COUNT}` | `&eLoaded chunks: &f{COUNT}` |
| `cleaner.stats.tps` | `&e服务器TPS: &f{TPS}` | `&eServer TPS: &f{TPS}` |
| `cleaner.command.description` | `清理地面物品和实体` | `Clean up ground items and entities` |
| `cleaner.clean.started.items` | `&a已开始清理 {COUNT} 个地面物品（分批处理中）...` | `&aStarted cleaning {COUNT} ground items (processing in batches)...` |
| `cleaner.clean.started.entities` | `&a已开始清理 {COUNT} 个实体（分批处理中）...` | `&aStarted cleaning {COUNT} entities (processing in batches)...` |
| `cleaner.clean.started.all` | `&a已开始清理 {ITEMS} 个物品和 {ENTITIES} 个实体（分批处理中）...` | `&aStarted cleaning {ITEMS} items and {ENTITIES} entities (processing in batches)...` |
| `cleaner.status.tps` | `&eTPS: {TPS}` | `&eTPS: {TPS}` |
| `cleaner.status.tps.critical` | `&c⚠ TPS严重过低，智能清理阈值已降低{PERCENT}%` | `&c⚠ TPS is critically low; smart cleanup thresholds lowered by {PERCENT}%` |
| `cleaner.status.tps.low` | `&e⚠ TPS较低，智能清理阈值已降低{PERCENT}%` | `&e⚠ TPS is low; smart cleanup thresholds lowered by {PERCENT}%` |
| `cleaner.tps.status.critical` | `&c{TPS} (严重)` | `&c{TPS} (Critical)` |
| `cleaner.tps.status.low` | `&e{TPS} (偏低)` | `&e{TPS} (Low)` |
| `cleaner.tps.status.normal` | `&a{TPS} (正常)` | `&a{TPS} (Normal)` |
| `cleaner.log.server.detected` | `检测到服务端: {SERVER}` | `Detected server: {SERVER}` |
| `cleaner.log.tps.monitor.initialized` | `TPS 监控已初始化。服务端: {SERVER}` | `TPS monitor initialized. Server: {SERVER}` |
| `cleaner.log.unknown.entity.type` | `未知的实体类型: {TYPE}` | `Unknown entity type: {TYPE}` |
| `cleaner.log.no.known.entity.types` | `config/cleaner.yml 中的 entity.types 未指定任何已知实体类型；定时和手动实体清理均不会移除任何实体。` | `entity.types in config/cleaner.yml names no known entity type; scheduled and manual entity cleanup remove nothing.` |
| `cleaner.log.empty.warn.times` | `config/cleaner.yml 中的 {KEY} 为空，或没有任何可用的整数秒；已改用默认值 {DEFAULT}。` | `{KEY} in config/cleaner.yml is empty or holds no usable whole number of seconds; the default {DEFAULT} is used instead.` |
| `cleaner.log.unknown.whitelist.material` | `config/cleaner.yml 的 item.whitelist 中列出了 {VALUE}，它不是材料名，不会保护任何物品，已忽略。` | `item.whitelist in config/cleaner.yml lists {VALUE}, which is not a material name; it protects nothing and is ignored.` |
| `cleaner.removed.key.warning` | `[UltiCleaner] {FILE} 仍包含 '{KEY}'，当前版本已不再读取该键。{REASON} 从文件中删除该键即可消除此警告。` | `[UltiCleaner] {FILE} still contains '{KEY}', which this version no longer reads. {REASON} Delete the key from the file to silence this warning.` |
| `cleaner.removed.key.reason.prefix` | `从未有任何代码读取这个键，所以从没有消息因它加上前缀，删除它不会改变你看到的任何内容。清理广播中的前缀是该广播自身文本的一部分：要修改某条消息，请编辑对应的 'messages.*' 键（UltiKits/UltiCleaner#18）。` | `Nothing ever read this key, so no message was ever prefixed from it and deleting it changes nothing you see. The prefix in a cleanup broadcast is part of that broadcast's own text: edit the 'messages.*' key for the message you want to change (UltiKits/UltiCleaner#18).` |
| `cleaner.removed.key.reason.chunk` | `区块卸载功能已移除：服务端引擎本身就会卸载闲置区块，所以本模块的实现只可能触及服务端有意保留的那些区块。没有替代设置（UltiKits/UltiCleaner#27）。` | `Chunk unloading was removed: the server engine already unloads idle chunks by itself, so this module's version could only ever reach the chunks the server deliberately keeps resident. There is no replacement setting (UltiKits/UltiCleaner#27).` |
| `cleaner.cleaner.config.comment.item.enabled` | `启用物品清理` | `Enable ground-item cleanup` |
| `cleaner.cleaner.config.comment.item.interval` | `清理间隔（秒）` | `Item cleanup interval (seconds)` |
| `cleaner.cleaner.config.comment.item.warn.times` | `清理前警告时间点（秒）` | `Warning times before an item cleanup (seconds)` |
| `cleaner.cleaner.config.comment.item.whitelist` | `物品白名单（不会被清理的物品）` | `Item whitelist (items that are never cleaned)` |
| `cleaner.cleaner.config.comment.item.ignore.named` | `忽略有自定义名称的物品` | `Ignore items with a custom name` |
| `cleaner.cleaner.config.comment.item.ignore.recent` | `忽略刚掉落的物品（秒）` | `Ignore freshly dropped items (seconds)` |
| `cleaner.cleaner.config.comment.entity.enabled` | `启用实体清理` | `Enable entity cleanup` |
| `cleaner.cleaner.config.comment.entity.interval` | `实体清理间隔（秒）` | `Entity cleanup interval (seconds)` |
| `cleaner.cleaner.config.comment.entity.warn.times` | `实体清理前警告时间点（秒）` | `Warning times before an entity cleanup (seconds)` |
| `cleaner.cleaner.config.comment.entity.types` | `要清理的实体类型` | `Entity types to clean` |
| `cleaner.cleaner.config.comment.entity.whitelist.named` | `不清理有自定义名称的实体` | `Do not clean entities with a custom name` |
| `cleaner.cleaner.config.comment.entity.whitelist.leashed` | `不清理被拴绳栓住的实体` | `Do not clean leashed entities` |
| `cleaner.cleaner.config.comment.entity.whitelist.tamed` | `不清理被驯服的实体` | `Do not clean tamed entities` |
| `cleaner.cleaner.config.comment.worlds.blacklist` | `不进行清理的世界` | `Worlds that are never cleaned` |
| `cleaner.cleaner.config.comment.smart.enabled` | `启用智能清理（基于实体数量阈值自动触发）` | `Enable smart cleanup (triggered automatically when entity counts pass a threshold)` |
| `cleaner.cleaner.config.comment.smart.item.threshold` | `物品数量阈值（超过此数量触发智能清理）` | `Item count threshold (smart cleanup triggers above this number)` |
| `cleaner.cleaner.config.comment.smart.mob.threshold` | `生物数量阈值（超过此数量触发智能清理）` | `Mob count threshold (smart cleanup triggers above this number)` |
| `cleaner.cleaner.config.comment.smart.cooldown` | `智能清理冷却时间（秒）` | `Smart cleanup cooldown (seconds)` |
| `cleaner.cleaner.config.comment.batch.size` | `每tick清理的实体数量（分批清理减少卡顿）` | `Entities cleaned per tick (cleaning in batches reduces lag)` |
| `cleaner.cleaner.config.comment.batch.show.progress` | `向OP显示清理进度` | `Show cleanup progress to operators` |
| `cleaner.cleaner.config.comment.tps.adaptive.enabled` | `启用TPS自适应阈值调整` | `Enable TPS-adaptive thresholds` |
| `cleaner.cleaner.config.comment.tps.sample.window` | `TPS采样窗口（1m/5m/15m）` | `TPS sampling window (1m/5m/15m)` |
| `cleaner.cleaner.config.comment.tps.low.threshold` | `低TPS阈值` | `Low TPS threshold` |
| `cleaner.cleaner.config.comment.tps.critical.threshold` | `严重低TPS阈值` | `Critical TPS threshold` |
| `cleaner.cleaner.config.comment.tps.low.reduction` | `低TPS时阈值降低百分比` | `Threshold reduction percentage when TPS is low` |
| `cleaner.cleaner.config.comment.tps.critical.reduction` | `严重低TPS时阈值降低百分比` | `Threshold reduction percentage when TPS is critical` |
| `cleaner.cleaner.config.comment.messages.warn` | `清理警告消息 ({TIME}为剩余秒数)` | `Cleanup warning message ({TIME} is the remaining seconds)` |
| `cleaner.cleaner.config.comment.messages.entity.warn` | `实体清理警告消息` | `Entity cleanup warning message` |
| `cleaner.cleaner.config.comment.messages.item.cleaned` | `物品清理完成消息 ({COUNT}为清理数量)` | `Item cleanup finished message ({COUNT} is the number cleaned)` |
| `cleaner.cleaner.config.comment.messages.entity.cleaned` | `实体清理完成消息 ({COUNT}为清理数量)` | `Entity cleanup finished message ({COUNT} is the number cleaned)` |
| `cleaner.cleaner.config.comment.messages.smart.triggered` | `智能清理触发消息` | `Smart cleanup triggered message` |
| `cleaner.cleaner.config.comment.messages.clean.progress` | `清理进度消息` | `Cleanup progress message` |
| `cleaner.cleaner.config.comment.messages.clean.cancelled` | `清理被取消消息` | `Cleanup cancelled message` |
| Removed (no replacement) | `已按服务器语言写入 {FILE} 中的消息，但保存失败: {ERROR}` | `Could not save {FILE} after writing its messages in the server's language: {ERROR}` |
