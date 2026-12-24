# tokaSigns

告示牌插件：一般告示牌的複製與編輯、點一下就執行的功能牌、狀態牌、跑馬燈，以及檢查與修復。指令是 `/sign`（別名 `/signs`）。

遊戲內說明：`/sign menu`（安裝 tokaProfiles 時，也可從城市通的「告示牌」開啟）。視窗依權限顯示可看的教學。

## 基礎功能（只需 tokaSigns）

| 功能 | 怎麼用 | 權限 |
| --- | --- | --- |
| 教學與功能狀態 | `/sign menu`：各功能是否可用、用法教學 | `tokaSigns.guide`，所有人 |
| 編輯牌面 | `/sign edit` 後點告示牌：一般牌改四行，功能牌改代碼 | `tokaSigns.edit` |
| 複製貼上 | `/sign copy`、`/sign paste` 後點告示牌 | `tokaSigns.copy`、`tokaSigns.paste` |
| 狀態牌 | 第一行寫 `status`；內容由 `status-sign.lines` 決定 | `tokaSigns.type.41` |
| 跑馬燈 | 第一行 `scroll`、第二行看板名稱；`/sign boards` 維護內容與顯示時段 | `tokaSigns.type.42`、`tokaSigns.boards` |
| 管理視窗 | `/sign admin`：列表、搜尋、傳送、改代碼、重繪（不刪除） | `tokaSigns.manage` |
| 檢查與修復 | `/sign check`、`refresh`、`repair` | 見指令表 |
| 自動清理與修復 | 背景執行 | 設定 `maintenance.auto-clean.*` |

**跑馬燈組合**：同一高度、同一朝向、左右相鄰且看板名稱相同的牌子會接成一面長看板（最多 16 塊）。每一行放得下就置中不動，放不下才捲動。懸掛式告示牌與斜放的立牌不組合。字寬為估計值，中英混排可能略有偏移。

## 擴充功能（需搭配其他插件）

| 功能 | 需要 | 牌面寫法（第 1 行／第 2 行） | 類型與權限 |
| --- | --- | --- | --- |
| 區域傳送 | tokaPortal | `tpr`／區域代碼 | `tokaSigns.type.10` |
| 公共傳送點 | tokaPortal | `tpp`／傳送點名稱 | `tokaSigns.type.11` |
| 領地傳送 | tokaLand、tokaPortal | `tpl`／領地 UUID | `tokaSigns.type.12` |
| 呼叫礦車 | tokaTrain | `cart`／節數；第 3 行開往方向（N、S、E、W）、第 4 行路線，都可留空 | `tokaSigns.type.51` |
| 列車設施 | tokaTrain | `train`／功能，目前有 `道岔`（`switch`）；其餘各行見 tokaTrain | `tokaSigns.type.<ID>`，ID 見 `types.yml` |
| 購買商品 | tokaShop | `b`／商品代碼 | `tokaSigns.type.31` |
| 回收商品 | tokaShop | `s`／商品代碼 | `tokaSigns.type.32` |
| 物品管理 | tokaShop | `item`／留空 | `tokaSigns.type.33` |
| 跑馬燈顯示廣播 | tokaDisplay | 看板內容寫 `{broadcast}` | 同跑馬燈 |
| 無法使用時的頂部提示 | tokaDisplay | 未安裝時改用聊天室 | 無 |
| 城市通入口 | tokaProfiles | 城市通的「告示牌」 | `tokaSigns.guide` |
| 狀態牌的流量數值 | 支援流量統計的伺服器核心 | `{up}`、`{down}`；其他核心顯示 0 | 同狀態牌 |

第 3、4 行除了類型自己註冊使用的以外要留空；目前 `cart` 與 `train` 使用。`tps`（類型 13）與 `pay`（類型 21）保留給其他功能插件，目前沒有插件提供。`/sign menu` 的「功能狀態」會列出哪些類型可用。

## 告示牌代號

狀態牌與跑馬燈可用：`{tps}`、`{load}`、`{up}`、`{down}`、`{online}`、`{max}`、`{ping}`、`{memory}`、`{memory-max}`、`{uptime}`；`{broadcast}` 僅限跑馬燈。

## 自動清理與修復

背景定時檢查已載入區塊，牌子已經不在的登記資料（爆炸、活塞、指令、還原世界等造成）連續幾次檢查都找不到才自動移除；位置上仍是告示牌方塊的絕不移除；一次超過上限就整批不動並在後台提醒；移除的內容寫在 `plugins/tokaSigns/removed-signs.log`，可以照內容補回。牌子還在但資料遺失或牌面和登記不符時，依登記重寫。

## 指令

| 指令 | 用法 | 說明 | 權限 |
| --- | --- | --- | --- |
| `/sign menu` | `/sign menu` | 教學與功能狀態視窗 | `tokaSigns.guide`，所有人 |
| `/sign help` | `/sign help` | 顯示說明 | `tokaSigns.help`，所有人 |
| `/sign admin` | `/sign admin` | 管理視窗：列表、搜尋、傳送、改代碼、重繪 | `tokaSigns.manage` |
| `/sign boards` | `/sign boards` | 跑馬燈看板視窗：內容、顯示時段；`{broadcast}` 帶入 tokaDisplay 廣播 | `tokaSigns.boards` |
| `/sign cancel` | `/sign cancel` | 取消操作，保留剪貼簿 | `tokaSigns.cancel`，所有人 |
| `/sign reload` | `/sign reload` | 重讀設定、語言與看板 | `tokaSigns.reload` |
| `/sign status` | `/sign status` | 登記數、事件接管與保護服務狀態 | `tokaSigns.status` |
| `/sign edit` | `/sign edit` | 點選告示牌後編輯 | `tokaSigns.edit` |
| `/sign copy` | `/sign copy` | 點選一般告示牌複製文字 | `tokaSigns.copy` |
| `/sign paste` | `/sign paste` | 點選一般告示牌貼上文字 | `tokaSigns.paste` |
| `/sign set` | `/sign set <類型名稱或ID> <代碼>` | 點選告示牌設為功能牌；代碼不可含空白，狀態牌填 `-` | `tokaSigns.set` 及 `tokaSigns.type.<ID>` |
| `/sign inspect` | `/sign inspect <ID> [--force]` | 對照單一告示牌的位置、牌面與功能設定 | `tokaSigns.inspect` |
| `/sign check` | `/sign check <ID｜all> [--force]` | 分批唯讀檢查 | `tokaSigns.check` |
| `/sign refresh` | `/sign refresh <ID｜all> [--force]` | 分批依設定更新牌面文字與發光狀態 | `tokaSigns.refresh` |
| `/sign repair`、`/sign fix` | `/sign repair <類別｜all> [--force]` | 排隊檢查並修復指定類別或全部功能牌 | `tokaSigns.repair`，預設 OP |
| `/sign jobs` | `/sign jobs [cancel]` | 查看維護進度／取消後續處理 | `tokaSigns.jobs`、`tokaSigns.jobs.cancel` |

修復類別可填 `tpr`、`tpp`、`tpl`、`tps`、`pay`、`buy`、`sell`、`item`、`status`、`scroll`、`cart`、其他插件註冊的關鍵字或類型 ID；`all` 會檢查所有已登記功能牌。

`fix`／`repair`／`refresh` 每次都會重新套用發光狀態並重送牌面，即使伺服器記錄已相符，也不會因此略過客戶端更新。結果中的 `UPDATED` 是資料有修正，`RESENT` 是狀態已相符但再次送出；這表示伺服器已發送，不代表客戶端已確認收到。一般工作略過未載入區塊，完成時會列出 `CHUNK_UNLOADED` 等原因；需要處理所有已掛載世界內的既有區塊時使用 `/sign fix all --force`，仍依效能分批執行。

除標示「所有人」者，權限預設皆為 OP；`tokaSigns.admin` 視為擁有全部權限。`--force` 會載入既有區塊，另需 `tokaSigns.force`；破壞功能牌需 `tokaSigns.break`。

## 設定 config.yml

`/sign reload` 可重讀設定；`storage.backend` 需重新啟動。看板內容在 `boards.yml`。

| key | 預設 | 說明 |
| --- | --- | --- |
| `actions.enabled` | `true` | 是否由本插件接管告示牌的點擊、建立、編輯與破壞 |
| `messages.use-failed-seconds` | `5` | 告示牌無法使用時，tokaDisplay 頂部訊息的停留秒數（1–60）；未安裝 tokaDisplay 時改用聊天室，同一玩家 2 秒內只提示一次 |
| `signs.glow` | `true` | 讓功能牌文字發光並顯示外框；建立與修復會同步狀態給線上玩家 |
| `status-sign.lines` | 標題、TPS、載入、流量 | 狀態牌四行；代號 `{tps}` `{load}` `{up}` `{down}` `{online}` `{max}` `{ping}` `{memory}` `{memory-max}` `{uptime}` |
| `marquee.interval-ticks` | `10` | 跑馬燈每移動一個字的間隔（4–100） |
| `maintenance.auto-clean.enabled` | `true` | 是否啟用自動清理 |
| `maintenance.auto-clean.interval-minutes` | `10` | 兩次檢查相隔分鐘數 |
| `maintenance.auto-clean.confirm-passes` | `3` | 連續幾次檢查都沒有牌子才移除（2 以上） |
| `maintenance.auto-clean.max-per-pass` | `20` | 一次最多移除幾筆，超過整批不動 |
| `maintenance.fix-flash.enabled` | `true` | 修復牌面時先閃一下輸入排版（類型字與代碼），再換成顯示排版 |
| `maintenance.fix-flash.ticks` | `12` | 輸入排版停留的 tick 數（1–100） |
| `maintenance.auto-clean.repair` | `true` | 牌子還在但資料遺失或牌面不符時自動修復 |
| `maintenance.auto-clean.log-keep-days` | `14` | removed-signs.log 保留天數，0 表示不刪 |
| `maintenance.normal.max-records` | `32` | 一般維護每 tick 最多處理幾筆（1–128） |
| `maintenance.normal.budget-ms` | `2` | 一般維護每 tick 最多花費毫秒 |
| `maintenance.normal.min-tps` | `17` | TPS 低於此值就暫停維護 |
| `maintenance.force.max-records` / `budget-ms` / `min-tps` | `2` / `1` / `18` | `--force` 維護的對應上限，因為要載入區塊所以較保守 |

## 串接

其他插件於啟用後呼叫 `dev.toka.signs.Main` 的靜態方法，提供功能牌的實際動作。

| 方法 | 參數 | 用途 |
| --- | --- | --- |
| `registerType` / `unregisterType` | 插件、關鍵字、顯示名稱、教學文字 | 新增告示牌類型，回傳類型 ID |
| `registerPolicy` / `unregisterPolicy` | 擁有者名稱、`Policy` | 提供保護判斷（允許、拒絕、尚未就緒），沒有 Policy 時功能牌動作會被拒絕 |
| `registerAction` / `unregisterAction` | 類型 ID、`Action` | 提供該類型功能牌被點擊時的動作 |
| `registerDisplayDataProvider` / `unregisterDisplayDataProvider` | 類型 ID、`DisplayDataProvider` | 提供 JSON 業務資料；牌面文字與色碼由 tokaSigns 按舊版格式產生 |
| `registerCodeLines` / `unregisterCodeLines` | 類型 ID、行數 1–3 | 代碼使用第 2 行起的幾行，以逗號合成代碼 |
| `registerDefinition` / `unregisterDefinition` | 類型 ID、`Definition` | 相容舊版或自訂功能牌格式；內建類型 10、11、12、31、32、33 由 tokaSigns 格式器優先處理 |

`DisplayDataProvider.resolve` 回傳 JSON 字串。傳送類型 10、11 使用 `info`，類型 12 使用 `name`；購買／回收類型 31、32 使用 `itemName`、`quantity`、`amount`。provider 只負責提供仍由其他插件管理的資料，不應回傳已排版的告示牌文字。tokaSigns 產生與舊版成功使用後相同的動態版型，修復時也會重新讀取 provider 資料。類型 12 以 claim UUID 作為代碼、由 tokaLand 供應名稱、由 tokaPortal 執行傳送；任一 API 不可用時該類型不會出現在設定候選中。傳送類型 10、11、12 直接呼叫 tokaPortal；沒有註冊政策時以權限為準。

### 新增告示牌類型

```java
int type = Main.registerType(plugin, "train", "列車設施", "教學文字");
Main.registerCodeLines(type, 3);          // 選用：代碼用到第 2 到 4 行
Main.registerAction(type, (player, sign) -> true);
Main.registerDefinition(type, (player, sign, lines) -> new String[]{"", "", "", ""});
```

- 關鍵字為 2 到 16 個小寫英文字母、數字或底線，字母開頭，不能與內建類型或別名相同。
- 類型 ID 從 100 起依關鍵字配發並存於 `types.yml`，之後固定不變；請勿修改該檔。
- 註冊後，第一行寫關鍵字即可建立，並出現在 `/sign set`、教學視窗、指令補齊、檢查與修復。權限為 `tokaSigns.type.<ID>`，預設 OP。
- 同一插件再次註冊同一關鍵字會更新文字。插件停用時自動解除；已放置的告示牌保留，但沒有作用。

## 疑難排解

- **功能牌點了沒反應？** 用 `/sign status` 確認事件接管為是、保護服務已就緒，且該類型的插件已啟用。
- **看不到某個類型可以設定？** 需要該類型的 `tokaSigns.type.<ID>` 權限，且提供該類型的插件已就緒。

補齊使用 `repair` 與 `boards delete`；`fix`、`boards remove` 仍可手動輸入。

## 依賴

### 必要

| 項目 | 用途 |
| --- | --- |
| Nukkit | 伺服器核心 |

### 選用

| 項目 | 用途 |
| --- | --- |
| tokaDisplay | 看板廣播、頂端提示 |
| tokaLand | 領地傳送牌 |
| tokaPortal | 傳送牌 |
| tokaRegions | 區域傳送牌 |

jar 內已包含，不需另外安裝：tokaStorage（GPL-3.0）、tokaI18n（GPL-3.0）、Gson（Apache-2.0）、SnakeYAML（Apache-2.0）、SQLite JDBC（Apache-2.0）、SLF4J（MIT）。

Java 版本見 `pom.xml`。建置：`build.ps1`。

## 授權

以 [GNU General Public License v3.0](LICENSE) 授權。

Copyright © zisunny104 與貢獻者。

[授權沿革與致謝](ACKNOWLEDGMENTS.md)


## 指令入口

`/sign` 顯示插件簡介與可用入口，`/sign help` 查看完整指令說明。
`/sign menu` 開啟一般視窗，依原有功能權限提供操作。
`/sign admin` 開啟管理視窗，需具備對應管理權限。
原本由 `/sign menu` 開啟的管理視窗改由 `/sign admin` 開啟。
後台使用文字指令；視窗需在遊戲內開啟。

`/sign help [頁碼]` 每頁最多六項，依原有權限顯示說明。

`/sign guide` 仍可開啟教學視窗，指令提示使用 `/sign menu`。
