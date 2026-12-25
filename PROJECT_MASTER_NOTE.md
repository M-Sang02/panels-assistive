# Panels Assistive v0.3.0

## 2026-12-25 (b) — Chữ kí cố định cho mọi bản build

- Chữ kí đầu tiên (alias `panels`, mật khẩu `PanelsAssist2026`) từng được đẩy lên repo nên coi như đã lộ; nay bỏ khỏi repo và thay bằng chữ kí mới.
- Chữ kí mới: PKCS12, alias `panelsassist`, hạn 30 năm, nằm ở `D:\chu_ky_panels\panels-release.p12` cùng `keystore.properties`. Bản cũ để ở `D:\chu_ky_panels\cu_da_lo`. Không file nào trong số này còn trong repo; `.gitignore` chặn `keystore.properties`, `keystore/`, `*.p12`, `*.jks`, `*.pem`.
- `app/build.gradle.kts`: đọc `keystore.properties` ở gốc dự án trước, không có thì đọc biến môi trường `PANELS_KEYSTORE_PROPS` hoặc `D:/chu_ky_panels/keystore.properties`. `storeFile` tính tương đối theo thư mục chứa file properties. Không tìm thấy khoá thì build vẫn chạy nhưng không ký bằng khoá cố định.
- `.github/workflows/android.yml`: khoá lấy từ hai secret `KEYSTORE_BASE64` và `KEYSTORE_PROPS`; bước `Restore signing key` giải mã ra file tạm, bước `Check signing key` in alias và vân tay, bước `Remove signing key` xoá sau khi build.
- Lưu ý: bản cài cũ phải gỡ một lần trước khi cài APK ký bằng khoá mới.

## 2026-12-25 — Nền chỉ cho icon mặc định, thanh trượt chung, trình xem ảnh kiểu ColorOS, icon menu vòng cung, bỏ dòng đóng bằng bóng nổi

- `ItemLookEditor`: hàng **Nền** và bảng màu nền chỉ hiện khi nguồn icon là **Icon mặc định**. Chọn ảnh từ thư viện (kể cả trong hộp **Tạo lối tắt**) thì hai hàng này ẩn đi. Thanh trượt bo góc dùng chung một kiểu mảnh (rãnh 6dp, núm tròn 18dp) nên sửa trong bảng và thêm lối tắt trông giống nhau.
- `AppPrefs.imageWidgetViewMode()`: mặc định đổi sang `IMAGE_VIEW_FLOATING` — chạm widget ảnh mở **Phóng to trong cửa sổ nổi**. Hộp chọn trong `WidgetSettingsActivity` ghi chú lại chữ "Mặc định".
- `ImageViewerActivity` (xem ảnh toàn màn hình): bỏ dòng gợi ý dưới đáy. Chạm một lần vào ảnh ẩn thanh trên và hộp công cụ, chạm lần nữa hiện lại. Hộp công cụ là một khung kính ở đáy, bốn nút chỉ có icon: `<`, sửa (`pencil`), chia sẻ (`share-2`), `>`. Giữ nhấn vẫn mở hộp cũ (sao chép thông tin ở trang thông tin).
- Icon **Menu vòng cung**: font Lucide không có ký tự giống thực tế, nên `ArcMenuGlyph` tự vẽ: một tấm bo góc, vòng kính ở giữa và ba chấm thẳng hàng bên trái (theo ảnh mẫu của người dùng). Dùng chung cho `LucideGlyphView` (dòng cài đặt, hộp chọn hành động, nhấn giữ app) và mọi chỗ vẽ icon ra bitmap (`IconPacks.actionPlateBitmap`, `GlassUi.shortcutIcon`, ô xem trước lối tắt, ô Quick Settings, widget). Lối tắt trên launcher dùng `drawable/ic_shortcut_radial.xml` vẽ đúng hình đó: tấm trắng bo góc, lỗ tròn màu nền, ba chấm bên trái (chấm giữa đậm, hai chấm kia mờ 55%).
- Cài đặt **Khi chạm ngoài bảng**: lựa chọn "Đóng bằng nút bóng nổi" chỉ bị bỏ ở **Bảng mở rộng và thanh trượt sáng**. Bảng tiện ích và Menu vòng cung vẫn giữ đủ ba lựa chọn. Bảng thanh bên giữ lựa chọn thứ ba nhưng đổi tên thành **"Trượt bảng vào mép để đóng"**. `AppPrefs.outsidePanelAction(context, target)` tự trả về "Đóng bảng trước" khi bảng mở rộng còn lưu giá trị cũ.

## 2026-12-24 (10) — Chọn màu icon khi bật nền và sửa kiểu gói khi có nền

- `ItemLookEditor`: dưới hàng chọn màu nền có thêm hàng **Màu icon** với hai ô tròn trắng và đen. Chạm ô để chọn, chạm lại để về tự động. Chỉ hiện khi bật Nền.
- Chuỗi `ROUND|bo_góc|kiểu_gói|màu_ARGB` thêm trường thứ năm: `0` tự động, `1` trắng, `2` đen. Chuỗi ba và bốn trường cũ vẫn đọc được. Thêm `IconPacks.glyphTintOf()`, `tintOn()`, `packStyledOf()`.
- Lỗi cũ: khi bật nền, `previewBitmap()` truyền `packStyled = false` nên kiểu gói mất tác dụng. Giờ nền được vẽ trước rồi mới áp kiểu gói lên trên, giống lúc không có nền. Ô xem trước của bảng cũng làm như vậy.
- Icon hành động: `actionPlateBitmap()` nhận thêm màu glyph; ô xem trước của bảng cũng áp kiểu gói cho nền hành động.
- Icon thường và ảnh có nền: `plateWithIcon()` tô icon theo màu đã chọn (giữ hình dạng bằng `SRC_IN`), còn tự động thì giữ màu gốc.

## 2026-12-24 (9) — Tỉ lệ mặc định của app, lối tắt hành động và shortcut mới

- `AssistiveCore.addPanelItem()`: thêm `PanelItem.withDefaultSpan(columns, rows)` nên mọi đường thêm mục đều được cỡ mới. Bảng 1x1–5x5 tạo 1x1, 6x6–9x9 tạo 2x2, 10x10–12x12 tạo 3x3, 13x13 trở lên tạo 4x4 (không lớn hơn). Bảng lệch dùng cạnh nhỏ hơn (5x8 → 1x1, 10x14 → 3x3).
- Mục đã có cỡ riêng, widget và mục khôi phục sau khi xoá thì giữ nguyên cỡ. Nếu bảng chật, không tìm được chỗ cho cỡ mới thì mục vẫn được thêm ở 1x1 để không đè lên ô khác.

## 2026-12-24 (8) — Thứ tự nút cửa sổ ảnh nổi và tỉ lệ mặc định của widget mới

- `ImageFloatingViewerActivity`: hàng nút dưới ảnh đổi thành trái, **toàn màn hình**, chia sẻ, phải.
- `WidgetPickerActivity.savePendingWidget()`: thêm `defaultWidgetSpanCap(columns, rows)` tính cỡ tối đa khi thêm widget mới. Bảng vuông: 2x2–4x4 tối đa 2x2, 5x5–6x6 tối đa 3x3, 7x7–8x8 tối đa 4x4, 9x9 trở lên tối đa 5x5. Bảng lệch dùng cạnh nhỏ hơn (4x6 hoặc 6x4 tối đa 4x4), giới hạn 2..5. Cỡ thật vẫn theo kích thước nhà cung cấp nhưng không vượt mức trên; sửa tỉ lệ trong bảng vẫn phóng to được. Trường hợp thiếu thông tin widget dùng 2x2.

## 2026-12-24 (7) — Widget ảnh trên bảng: bảng tự ẩn khi mở hộp chọn ảnh

- Nguyên nhân: cửa sổ bảng là overlay nên nằm **trên** `ImageWidgetActivity` và hộp chọn ảnh của hệ thống, phải đóng bảng mới bấm được.
- `FloatBallService`: thêm `ACTION_HIDE_POPUP_TEMPORARY` + `hidePopupForActivity()` — ẩn cửa sổ bảng, bỏ lớp mờ, gỡ hộp công cụ và đặt `popupTemporarilyHidden = true`, nên **không xoá** bảng.
- `ImageWidgetActivity`: lúc mở gọi `hidePanelBehind()` (sau 120 ms, chỉ khi đã có quyền nổi và service đang chạy); lúc `onDestroy()` gửi `ACTION_REFRESH_WIDGETS` để bảng hiện lại kèm ảnh vừa thêm.
- Nhờ vậy: thêm ảnh từ widget ảnh trên bảng thanh bên / bảng tiện ích thì bảng tạm ẩn, chọn ảnh và cắt xong đóng hộp là bảng trở lại.

## 2026-12-24 (6) — Cửa sổ ảnh nổi có nút đổi sang phóng to toàn màn hình

- `ImageFloatingViewerActivity` ("Phóng to trong cửa sổ nổi"): hàng nút dưới ảnh giờ có **4 nút**: ảnh trước, chia sẻ ảnh, ảnh sau, **đổi trình xem** (`fullscreen`). Bấm nút đổi thì mở `ImageViewerActivity` cho đúng widget rồi đóng cửa sổ nổi; ảnh đang xem đã được ghi làm ảnh bìa nên trình xem toàn màn hình mở đúng ảnh đó.
- Sửa luôn tên glyph cho các nút toàn màn hình: `maximize` **không có trong font** `lucide_icons.tsv` nên nút bị trống. Đổi sang `fullscreen` ở `ImageFloatingViewerActivity`, `FloatBallService.showItemHoldToolbar()` và hộp chọn kiểu phóng to trong `WidgetSettingsActivity`.

## 2026-12-24 (5) — Cài đặt bảng (tiện ích + thanh bên) có công cụ thay icon

- `WidgetPanelSettingsActivity`: `EditMode` thêm `ICON`. Hàng nút dưới khi bật sửa giờ chia **4 ô**: di chuyển, tỉ lệ, xoá và **thay icon** (glyph `image`, `R.string.panel_icon_tool`). Áp dụng cho cả bảng tiện ích và bảng thanh bên vì hai bên dùng chung màn hình này (`side`).
- Bấm thay icon: `refreshButtons()` **ẩn ba nút kia**, chỉ còn nút thay icon; bấm lần nữa quay về `EditMode.ALL` để lấy lại đủ nút.
- Trong chế độ này mỗi ô xem trước có một lớp chạm trong suốt để **chọn ô** (`selectedItemId`); chỉ ô đang chọn có **viền sáng**.
- Ô đang chọn **không vẽ nút x / tỉ lệ / di chuyển**; chỗ nút x (góc trên phải) đổi thành **nút thay icon** mở `ItemIconActivity` cho đúng mục đó (`openItemIconEditor()`), nên sửa xong quay lại là thấy ngay. Widget không có nút này vì nó dùng ảnh riêng.

## 2026-12-24 (4) — Đổi icon chuyển vào hộp công cụ của chế độ sửa

- `showItemHoldToolbar()`: bảng tiện ích và bảng thanh bên **bỏ nút đổi icon** trong hộp khi nhấn giữ (chỉ còn bút và nút cửa sổ). Bảng mở rộng không có chế độ sửa nên vẫn giữ nút đó.
- Chế độ sửa có thêm công cụ **`PopupEditMode.ICON`** (glyph `image`, chuỗi mới `panel_icon_tool` = "Thay icon và tên"). Nó nằm **dưới bốn công cụ sửa / xoá / tỉ lệ / di chuyển** và trên nút thêm.
- Chọn công cụ này thì hộp công cụ **thu lại còn hai nút**: thay icon và thêm (`refreshPanelEditToolbar()` ẩn bốn nút kia, chiều cao hộp tính lại theo một nút). Bấm mũi tên để mở hộp thì tự thoát công cụ icon về `ALL`, nên không bị kẹt.
- Trong công cụ icon, chạm một app / lối tắt / lối tắt hành động để **chọn** ô đó: ô sáng viền như khi chọn để sửa, **ba nút ở ba góc ẩn hết**, và chỗ nút x (góc trên phải) đổi thành **nút thay icon** (`popupIconEditControl()`, tag `popup_icon`) mở đúng `ItemIconActivity` cho mục đó. Widget không có nút này vì nó dùng ảnh riêng.
- `applyPopupItemControls()`: thêm nhánh `iconTool` để ẩn ba handle và chỉ vẽ viền cho ô đang chọn.

## 2026-12-24 (3) — Nhấn giữ hỏi "sửa trước khi gán?", thêm nền màu cho icon

- `WidgetPickerActivity.attachIconLongPress()`: nhấn giữ một dòng app / lối tắt / lối tắt hành động giờ hỏi một câu nhỏ: **"Sửa trước khi gán?"** với hai nút tròn — **✕** bỏ qua, **✓** mở nhóm **Icon và tên** (`ItemLookEditor`) ngay trong danh sách chọn. **✓** trong hộp đó ghi icon/tên rồi **gán luôn** mục vào bảng tiện ích / bảng thanh bên / ô bảng mở rộng (hoặc vào đích của bộ chọn hành động) và đóng danh sách. Chạm thường vẫn gán ngay như trước, không hỏi.
- Mức ghi khi gán là mức mặc định theo bảng: `AppPrefs.setScopedIconOverride()` / `setScopedLabelOverride()` với `panelScope()`. Tên sửa xong được truyền vào chính lệnh gán, nên mục mới hiện đúng tên vừa đặt.
- Lối tắt hệ thống (tab Lối tắt) không có giá trị trước khi tạo, nên nhấn giữ đặt cờ `editNextAssign`, chạy đúng luồng tạo lối tắt rồi mới hỏi sửa ở `saveShortcut()` / danh sách lối tắt ứng dụng / dòng tối ưu pin.
- `ItemLookEditor` thêm hàng **"Nền"**: một công tắc, bật thì hiện ô chọn màu của app (`GlassUi.paletteRow`) kèm thanh **Độ trong suốt**. Nguồn là gói icon thì ẩn cả hàng nền. Mặc định **tắt**; riêng hộp Tạo lối tắt màn hình chính thì **bật sẵn** với màu nhấn của app.
- Màu nền lưu ngay trong chuỗi `ROUND|bo_góc|kiểu_gói|màu_ARGB`; giá trị ba trường cũ vẫn đọc được. Thêm `IconPacks.plateColorOf()`, `radiusOf()`, `contrastOn()`, `actionPlateBitmap()`, `plateWithIcon()`.
- Icon hành động có nền: nền lấy màu đã chọn, **glyph chuyển trắng, nền sáng thì chuyển đen** (`contrastOn()`). `FloatBallService.createPanelShortcut()` vẽ nền này cho mục hành động trong bảng; `IconPacks.resolveFor()` ghép nền cho app / lối tắt có nền riêng.

## 2026-12-24 (2) — Icon và tên riêng cho từng mục, sửa lại hộp "Tạo lối tắt"

- Hộp **Tạo lối tắt** (`GestureSettingsActivity.showShortcutSheet()`): bỏ công tắc "Áp dụng mặt nạ và lớp phủ" và bỏ lớp sáng (sheen). Thay bằng **thanh trượt độ bo góc** 0–100%, **mặc định 25%**. Thứ tự nguồn icon đổi thành **Icon mặc định → Thư viện ảnh → Lấy từ gói icon**.
- Công tắc **"Áp dụng kiểu của gói icon"** chỉ hiện khi gói icon đang chọn có khung (`iconback`/`iconmask`/`iconupon`, xem `IconPacks.packHasStyle()`). Bật thì icon mặc định hoặc ảnh dùng khung của gói thay cho bo góc.
- Chọn **Lấy từ gói icon** thì cả thanh trượt và công tắc kiểu gói đều ẩn, icon lấy nguyên từ gói.
- `IconPacks`: thêm `styleBitmap()` (bo góc hoặc ghép khung gói), `roundOverride()`, `resolveFor()`, `resolvePanel()`, `packHasStyle()`. Định dạng lưu ảnh giờ là `IMG|đường_dẫn|bo_góc|kiểu_gói`; định dạng cũ `IMG|đường_dẫn` và `PACK|gói|tên` vẫn đọc được. Icon mặc định có bo góc lưu bằng `ROUND|bo_góc|kiểu_gói`.
- `PanelItem` có thêm `iconOverride` và `labelOverride`; `ExpansionShortcut` cũng vậy. Cả hai được ghi/đọc trong `savePanelPages()` / `panelPages()` và `setExpansionShortcut()` / `expansionShortcuts()`. Nhờ vậy hai lối tắt cùng hành động có thể có icon và tên khác nhau.
- Hộp nhỏ mới **`ItemIconActivity`** (khai báo trong `AndroidManifest.xml`, theme trong suốt): xem trước icon, sửa tên, chọn nguồn icon, thanh trượt bo góc, công tắc kiểu gói, nút "Khôi phục mặc định". Dùng cho: một mục của bảng tiện ích, một mục của bảng thanh bên, một ô lối tắt của bảng mở rộng, hoặc mức mặc định của một app / lối tắt / hành động trong từng loại bảng.
- Mức mặc định theo bảng lưu bằng `AppPrefs.setScopedIconOverride()` / `setScopedLabelOverride()` với ba phạm vi `widget`, `side`, `expansion` (`PANEL_SCOPE_*`). Thứ tự hiển thị: icon riêng của mục → mặc định của bảng → gói icon / icon gốc.
- Nhấn giữ app / lối tắt / **lối tắt hành động** trong bảng tiện ích và bảng thanh bên: hộp công cụ có nút đổi icon mở `ItemIconActivity` cho đúng mục đó. Bảng mở rộng không có hộp công cụ.
- **Bảng mở rộng**: thẻ "Lối tắt bảng" có **nút bút** ở góc phải tiêu đề. Bấm bút để vào chế độ sửa icon; chạm một ô lối tắt sẽ mở hộp đổi icon và tên; bấm lại bút để xong.
- **Danh sách chọn** (app và hành động trong `WidgetPickerActivity`): nhấn giữ một dòng để mở hộp đổi icon và tên cho loại bảng đang chọn (bảng tiện ích / bảng thanh bên / bảng mở rộng).
- Bỏ hẳn mục **"Icon riêng cho app / lối tắt"** trong Giao diện và xoá `IconOverrideActivity`. Icon override cũ (`APP|...`) vẫn được đọc làm mặc định chung nên cài đặt cũ không mất.
- Bảng xem trước trong `WidgetPanelSettingsActivity` dùng `resolvePanel()` nên hiện đúng icon riêng của từng mục.

## 2026-12-24 (1) — Nhấn giữ app / lối tắt / widget hiện hộp công cụ ngay trên mục đó

- `AppPrefs`: thêm `holdToolbox()` / `setHoldToolbox()` (khoá `panel_hold_toolbox`, **mặc định bật**). Bật: nhấn giữ hiện hộp công cụ. Tắt: giữ nguyên cách cũ (nhấn giữ mở app theo chính sách cửa sổ nổi).
- Cài đặt `WidgetPanelSettingsActivity.settingsCard()`: thêm công tắc "Hộp công cụ khi nhấn giữ" kèm dòng mô tả; dùng chung cho cả bảng tiện ích và bảng thanh bên (một khoá).
- `FloatBallService.showHoldToolbar()`: hộp công cụ là một hàng ngang các nút tròn 40dp, canh **giữa theo mục**, đặt **ngay phía trên** mục (nếu sát mép trên thì đặt dưới mục), luôn nằm trong khung bảng. Có một lớp chạm trong suốt phủ cả bảng: chạm ra ngoài hộp thì **đóng hộp và nuốt luôn cú chạm đó**, nên mục bên dưới không bị mở.
- `showItemHoldToolbar()` chọn nút theo loại mục:
  - widget: bút (vào chế độ sửa, chọn sẵn mục).
  - lối tắt: bút + đổi hình.
  - app: bút + đổi hình + nút cửa sổ. Nút cửa sổ **ẩn khi tắt cửa sổ nổi**; icon theo đúng hành động nhấn giữ hiện tại — mở cửa sổ nổi thì icon cửa sổ nổi, mở toàn màn hình thì icon toàn màn hình (bấm nút cũng mở đúng kiểu đó).
- Nút đổi hình mở `IconOverrideActivity` với đúng mục (`EXTRA_TYPE` + `EXTRA_VALUE`) — cùng cửa sổ chọn ảnh / gói biểu tượng đang dùng cho icon riêng. `buildEntries()` của activity giờ đọc cả bảng tiện ích lẫn bảng thanh bên nên tìm được lối tắt của bảng thanh bên.
- `createPanelShortcut()`: nhấn giữ không còn tự mở app khi công tắc bật; khi tắt thì vẫn theo `FloatingApps.longPressLaunchEnabled()` như trước. Áp dụng cho cả hai bảng vì dùng chung hàm này.
- Widget: nội dung widget tự xử lý chạm nên thêm `attachHoldWatch()` gắn bộ theo dõi nhấn giữ lên **mọi view bên trong** widget; không ăn cú chạm thường, chỉ nuốt cú thả kết thúc nhấn giữ để widget không chạy thêm hành động.
- Ô trống: `showInlineEditButton()` giờ đặt nút bút **đúng giữa ô** (không còn theo điểm chạm), đi theo ô khi bảng di chuyển, và chạm ra ngoài để đóng — cùng cơ chế với hộp công cụ.
- `populateWidgetList()` gọi `dismissHoldToolbar()` trước khi vẽ lại, nên hộp không còn treo lại sau khi đổi bảng/mục.

## 2026-12-23 (8) — Bảng thanh bên dùng được "mờ toàn màn hình", blur đi theo bảng khi đóng

- `FloatBallService.applyPopupBlur()`: bỏ việc ép bảng thanh bên luôn dùng background blur (`sidePanelSurface ||`). Giờ bảng theo đúng mục đã chọn trong cài đặt: "mờ toàn màn hình" (`FLAG_BLUR_BEHIND` + `blurBehindRadius`) hoặc "mờ riêng bảng" (`setBackgroundBlurRadius`).
- `FloatBallService.applySideSlide()`: quay lại cách **dời cả cửa sổ** (`attributes.x = sideDockGap() - hiddenPx`) thay vì chỉ dịch nội dung. Blur bám theo cửa sổ nên đi cùng bảng khi kéo đóng, và bị cắt ở mép trái/phải của màn hình — không còn vệt mờ nằm lại chỗ dock.
- `popupSlideView.translationX` luôn = 0 (kính là view con của cửa sổ, đi cùng cửa sổ).
- Giữ nguyên: kéo từ nút mép hiện bảng sẵn cách mép 10dp (`dockSidePanelAtOnce()`), lò xo chậm mềm (`SIDE_SPRING_*` mục (6)), blur bo đúng bốn góc + nền cửa sổ bo góc (mục (5)).

## 2026-12-23 (7) — Widget ảnh/QR có nút bánh răng chọn kiểu phóng to, thêm cửa sổ nổi

- `AppPrefs`: thêm `imageWidgetViewMode()` / `setImageWidgetViewMode()` với `IMAGE_VIEW_FULLSCREEN = 0` (mặc định, như cũ) và `IMAGE_VIEW_FLOATING = 1`; một lựa chọn dùng chung cho mọi widget ảnh/QR.
- `WidgetSettingsActivity`: nút bánh răng (`glyphBadge("settings")`, sáng màu khi đang là cửa sổ nổi) cạnh tên thẻ "Ảnh / mã QR"; mở hộp thoại kính `showImageViewModeDialog()` với hai lựa chọn "Phóng to ảnh toàn màn hình" và "Phóng to trong cửa sổ nổi" (có dấu chọn). Đổi xong gọi `GlassWidgets.refreshAll()` để intent chạm của widget đổi theo.
- `GlassImageWidget.tapPending()`: chọn activity theo chế độ — toàn màn hình như cũ (`ImageViewerActivity`), hoặc `ImageFloatingViewerActivity`; mã request PendingIntent thêm slot 33 cho chế độ nổi.
- Mới `ImageFloatingViewerActivity` (trong `ImageWidgetActivity.kt`, khai báo ở `AndroidManifest.xml`): cửa sổ trong suốt giữa màn hình, nền tối nhẹ (`dimAmount = 0.45`), thẻ kính chứa khung ảnh vuông bo góc (cắt theo outline), chạm hai lần hoặc hai ngón để thu phóng (tới 8×), kéo để di ảnh khi đã phóng; dưới khung là `1 / n` và ba nút tròn: mũi tên trái, chia sẻ (ảnh đang xem), mũi tên phải. Chạm ra ngoài thẻ để đóng.
- Mở từ bảng: nếu quyền nổi đang bật và service đang chạy, activity gọi `FloatBallService.ACTION_HIDE_POPUP` sau 140 ms để đóng bảng thanh bên / bảng tiện ích trước, rồi cửa sổ ảnh mới hiện trên cùng.
- Ảnh xem cuối cùng vẫn được ghi làm ảnh bìa của widget (như trình xem toàn màn hình).

## 2026-12-23 (6) — Lò xo bảng thanh bên chậm và mượt, kéo ra là hiện sẵn cách mép 10dp

- Bảng thanh bên vẫn **giữ cơ chế lò xo** (`SpringAnimation` + `SpringForce`), nhưng hằng số đổi sang bản mềm: `SIDE_SPRING_DAMPING = 1f` (không nảy), `SIDE_SPRING_STIFFNESS_OPEN = 170f`, `SIDE_SPRING_STIFFNESS_CLOSE = 220f` (trước là 0.86 / 1000 / 1400) ⇒ bảng đi một mạch chậm, đều, không khựng.
- Hạ `MAX_SLIDE_SPEED` từ 12 xuống 6 (panel width/giây) ⇒ vuốt mạnh cũng không lao đi rồi hãm gấp.
- Kéo từ nút mép: bảng **hiện ngay tại chỗ, cách mép 10dp**, không có đoạn lò xo nảy ở khúc mở (`dockSidePanelAtOnce()` — giữ như mục (5), không đổi).
- Cách đóng giữ nguyên: kéo bảng vào mép bằng ngón tay, thả ra thì lò xo đưa về 0 rồi `removePopup()`.

## 2026-12-23 (5) — Bảng thanh bên có lại blur, blur bo theo đúng bốn góc

- Android lấy **viền bo của nền cửa sổ** (`Window` background drawable) để cắt vùng blur. Trước đây nền cửa sổ của bảng là `ColorDrawable` trong suốt không bo ⇒ vùng blur là hình chữ nhật, lộ vệt ở bốn góc.
- `showOverlayPanel()`: nền cửa sổ của bảng thanh bên giờ là `GradientDrawable` trong suốt **có `cornerRadius = dp(cornerDp)`** ⇒ blur chỉ vẽ trong đúng hình bo của bảng.
- `applyPopupBlur()`: bỏ điều kiện `!sidePanelSurface` ⇒ bảng thanh bên **bật lại blur cửa sổ**; kính trở lại alpha 168 khi có blur (255 khi không có).
- Bảng thanh bên luôn dùng **background blur** (`setBackgroundBlurRadius`, không dùng `blurBehindRadius`) vì chỉ kiểu này theo viền bo; nhờ vậy blur giữ nguyên khi bảng trượt về mép để đóng.
- Ghi chú cũ: mục (4) bên dưới là hướng đã bỏ (tắt hẳn blur).

## 2026-12-23 (4) — Bảng thanh bên bỏ hẳn blur cửa sổ: hết vệt mờ bốn góc, hết nháy khi đóng

- Nguyên nhân vệt mờ ở bốn góc: blur của Android là **một hình chữ nhật** phủ cả cửa sổ, còn bảng là hình bo góc. Bốn góc bo trong suốt nên blur lộ ra ngoài bảng, và mỗi lần bảng rời chỗ (lúc đóng) hệ thống phải tắt blur ⇒ thấy nháy.
- `FloatBallService.applyPopupBlur()`: thêm `sidePanelSurface` và cho bảng thanh bên **không bật blur cửa sổ** (`FLAG_BLUR_BEHIND`, `setBackgroundBlurRadius`, `blurBehindRadius` đều 0). Kính dùng bản đậm (`glass.alpha = 255` thay vì 168) nên bảng đỡ trong suốt hơn, bù lại phần blur mất đi.
- `showOverlayPanel()`: `fallbackRadius = 0` khi là bảng thanh bên ⇒ không chụp màn hình làm nền mờ (chế độ Trợ năng) cho bảng, tránh vệt mờ tràn ở góc bo.
- Bỏ hẳn cờ `sidePanelBlurDocked` và `syncSidePanelBlurToDock()`: trước đây blur bật khi vào chỗ và **tắt khi bảng rời chỗ**, chính là cái nháy khi đóng. Giờ kính giữ nguyên độ đậm suốt lúc mở, kéo và đóng.
- Cách đóng giữ như bản cũ: nội dung bảng trượt về mép rồi cửa sổ đóng; không còn trạng thái blur nào đổi giữa đường nên đóng mượt, không chớp.

## 2026-12-23 (3) — Bảng thanh bên hiện sẵn ở đúng chỗ, hết tràn mờ

- `FloatBallService.beginEdgePanelDragInternal()`: kéo từ nút mép giờ **hiện bảng ngay tại chỗ** cách mép phải 10dp, có blur, không trượt dần từ mép ra. Hàm mới `dockSidePanelAtOnce()` đặt thẳng `applySideSlide(1f)`.
- `dragEdgePanelInternal()`: bỏ qua khi bảng vừa hiện sẵn (`sidePanelDockedFromEdge`) — ngón tay chỉ đẩy nút mép, bảng đứng yên nên blur luôn nằm đúng dưới bảng, không còn vệt mờ tràn ra ngoài.
- `endEdgePanelDragInternal()` / `cancelEdgePanelDragInternal()`: thả tay thì giữ bảng đang mở (`finishSidePanelOpen()`), huỷ thì đóng luôn, không chạy lò xo.
- `prepareEdgePanelInternal()`: `sidePanelBlurDocked = false` để lần đặt vào chỗ sau đó thật sự bật blur. Kéo bảng vào để đóng vẫn giữ nguyên như cũ.

## 2026-12-23 (2) — Bảng thanh bên bám tay 100%, thả snap bằng lò xo

- `FloatBallService.applySideSlide()`: bỏ hẳn việc dời cửa sổ (`WindowManager.LayoutParams.x`). Giờ chỉ ghi **một** thuộc tính vẽ — `popupSlideView.translationX` — nên mỗi lần di tay không có relayout cửa sổ, không tính lại blur: đây là chỗ trước đây gây khựng.
- `applySideSlide()` thêm rubber-band: kéo vượt biên chỉ đi 15% quãng vượt, cửa sổ đứng yên ở chỗ gắn mép.
- `animateSideSlide()`: lò xo `SpringForce` damping 0,86; độ cứng 1000 khi mở và 1400 khi đóng; nhận vận tốc thả tay (chặn ±12 bề rộng bảng/giây), chốt đúng giá trị đích khi kết thúc.
- `handleSideSlideTouch()`: thêm `VelocityTracker` (`sideSlideVelocity()`), huỷ lò xo đang chạy khi ngón tay bắt đầu kéo, truyền vận tốc vào lò xo khi thả.
- `showOverlayPanel()`: nền kính của bảng thanh bên chuyển thành **view con** của `freeformContainer` (`sideGlassDrawable`), nền cửa sổ để trong suốt — kính đi theo nội dung nên không còn vệt mờ đọng ở chỗ gắn mép.
- `applyPopupBlur()`: `blurEnabled` chỉ bật khi bảng đã vào chỗ (`sideSlideProgress >= 0.99`), `syncSidePanelBlurToDock()` bật/tắt đúng một lần mỗi lần mở; alpha kính đọc từ `sideGlassDrawable`.

## 2026-12-23 (1) — Bảng thanh bên mờ suốt lúc kéo, không tự làm tối, đồng bộ hiệu ứng hộp chọn màu

- `FloatBallService.applySideSlide()`: cửa sổ bảng tự dời theo ngón tay, và **blur bật luôn** trong lúc kéo lẫn lúc thả — bảng đọc ra như kính ngay từ lần di tay đầu, không đợi vào chỗ. Bỏ hẳn `suspendSidePanelBlur()` / `resumeSidePanelBlur()` và cờ `sidePanelBlurSuspended`; `applyPopupBlur()` không còn nhánh chờ blur.
- Bỏ tự làm tối khi mở bảng thanh bên: `dimAmount = 0` cho bảng thanh bên ở cả `showOverlayPanel()` và `applyPopupBlur()`, nên nền phía sau sáng nguyên, không tối dần rồi sáng lại.
- `GlassDialogs`: thêm tham số `dimAmount` (mặc định 0.6f như cũ) cho `sheet()` và `build()`, và hàm `revealSheet()` dùng chung — mọi hộp kính vào bằng hiệu ứng mờ dần + phóng nhẹ từ 0.96 lên 1 trong 180ms (giống bảng), tôn trọng việc tắt hoạt ảnh của hệ thống.
- `PanelColorPicker`: mở bằng `GlassDialogs.sheet(..., dimAmount = 0f)` — cùng cách với bảng thanh bên, không tự làm tối và có cùng hiệu ứng vào, nên nút chọn màu đồng bộ với bảng.

## 2026-12-21 (2) — Thoát sửa bảng, bỏ chạm 3 lần ở thanh bên, hộp thoại vị trí mới

- Bỏ dòng "Chạm 3 lần mở nhanh cài đặt bảng" trong màn sửa bảng thanh bên (`settingsCard()` chỉ thêm khi `!side`). `openPanelSettingsFromPopup()` trả về sớm khi `sidePanelOpen`, nên chạm 3 lần bóng nổi không mở cài đặt bảng thanh bên.
- Thoát sửa bảng (bảng tiện ích và bảng thanh bên): chạm 1 lần ngoài bảng hiện gợi ý, chạm 2 lần nhanh hoặc **nhấn giữ** ngoài bảng thì `exitPanelEditMode()`; nhấn giữ ô đen/ô đang chọn và nhấn giữ nút thanh bên vẫn thoát như cũ; chạm hoặc giữ bóng nổi vẫn thoát.
- Nhấn giữ ngoài bảng được bắt trong `Dialog.dispatchTouchEvent` (bảng ở chế độ sửa là focusable nên view con không nhận `ACTION_OUTSIDE`): theo dõi `ACTION_DOWN` ngoài cửa sổ, hẹn giờ `getLongPressTimeout()`, huỷ khi ngón tay di chuyển quá `scaledTouchSlop`, và xử lý chạm đơn/đúp ở `ACTION_UP`.
- Hộp thoại "Di chuyển vị trí" (`EdgeSidebarSettingsActivity.showPositionPanel`) làm lại: nền đặc tối `rgb(15,23,35)`, hai cột — bên trái tên hộp, ghi chú, ô nhập phần trăm (gõ bàn phím, tự kéo thanh bên theo), bên phải thanh trượt dọc; dưới cùng nút ✓ xác nhận và đóng. Dùng chung cho vị trí dọc và vị trí khi ngang.
- `VerticalPositionBar`: bỏ các vạch mốc và bỏ hãm bước 10%, thêm `setPercentOutside()` để ô nhập điều khiển con trượt.

## 2026-12-21 (1) — Bóng nổi khi sửa bảng thanh bên, nhấn 2 lần ngoài bảng, chế độ ngang đầy đủ

- `FloatBallService.showFloatBall()`: khi `sidePanelToolsBallBorrowed()` thì đặt bóng ngay vào nửa màn hình đối diện bảng bằng `borrowedBallX()` / `borrowedBallY()`. Mọi lần dựng lại bóng (mở chế độ sửa, `bringFloatBallToFront()`) đều đậu đúng chỗ, không bị cửa sổ bảng che, và hộp công cụ nằm cạnh bóng trong nửa tự do.
- Nhấn 2 lần ngoài bảng khi sửa: thêm `Dialog.dispatchTouchEvent` riêng cho bảng tiện ích trong `showOverlayPanel()`. Nó nhận cả `ACTION_OUTSIDE` và `ACTION_DOWN` nằm ngoài cửa sổ bảng (bảng focusable chặn ngoài nên view con không nhận được), rồi gọi `handlePanelOutsideTouch()`: lần đầu hiện gợi ý, lần hai trong `getDoubleTapTimeout()` thì `exitPanelEditMode()`.
- `EdgeSidebarPrefs`: thêm khoá riêng cho chế độ ngang `edge_sidebar_landscape_thickness` và `edge_sidebar_landscape_position`; `config()` dùng độ dày và vị trí riêng khi xoay ngang; `panelGapDp()` cũng theo độ dày khi ngang.
- `EdgeSidebarSettingsActivity`: thứ tự cài đặt là (1) Bảng thanh bên, (2) Màu và viền, (3) Kích thước và vị trí, (4) Chế độ ngang. Bật chế độ ngang thì hiện bên dưới đầy đủ như mục 3 nhưng riêng cho màn ngang: di chuyển vị trí, chiều dài nút, độ dày nút, độ dày vùng bắt chạm, và nút "Mở cài đặt bảng khi ngang".
- `WidgetPanelSettingsActivity`: tab dọc/ngang hiện cho bảng thanh bên khi bật chế độ ngang; sửa bảng ngang của thanh bên không cần bật tuỳ chọn bảng ngang chung; giữ `EXTRA_SIDE_PANEL` khi đổi tab; tiêu đề "Bảng thanh bên khi ngang".
- `FloatBallService.usesLandscapeLayout()`: khi bảng thanh bên đang mở, chế độ ngang của thanh bên đủ để dùng bộ bảng thanh bên dạng ngang thay cho bộ dọc.

## 2026-12-20 (6) — Thanh bên tách hẳn bóng nổi, vùng chạm theo nút, kiểu thanh giống ảnh

- Màn hình ngang: nút luôn căn giữa mép (`positionPercent = 50` khi `landscape`), không dùng vị trí dọc của màn dọc. Chế độ ngang mặc định bật (`KEY_LANDSCAPE` mặc định `true`).
- Bóng nổi và thanh bên không còn liên quan: bỏ `EdgeSidebarHost.setCovered(...)` trong `refreshFloatBallCloseState()`, nên mở bảng/menu vòng không ẩn thanh bên.
- Tắt bóng nổi không còn dừng service: `FloatBallService.stop()` chỉ gửi `ACTION_STOP` khi thanh bên đang bật; nhánh `ACTION_STOP` gọi `keepFloatBallAvailable()` thay vì `stopSelf()`. Các chỗ `stopSelf()` sau khi tắt bóng (dừng ghi màn hình, kết thúc tìm kiếm màn hình) cũng kiểm thêm `EdgeSidebarPrefs.enabled`.
- Vùng chạm = đúng chiều dài nút (bỏ phần cộng thêm 20dp), nên vuốt chỉ ăn trong khoảng nút hiển thị và dài ra khi tăng "Chiều dài nút".
- Nút vẽ sát mép trong vùng chạm (trái/phải theo mép), bo tròn hai đầu bằng nửa độ dày, độ dày mặc định 6dp. Kéo vào thì nút chạy theo ngón tay tới 24dp (bằng ngưỡng chạy hành động) rồi bật lại.

## 2026-12-20 (5) — Thanh bên: kích thước nút, vị trí, viền, chế độ ngang

- Bỏ dòng "Tự động đổi bên" trong cài đặt bóng nổi (mục "gim vào cạnh bên" đã bỏ trước đó). `AppPrefs.floatBallAutoMirror` vẫn còn trong mã nhưng không còn màn hình.
- Chế độ nghỉ chuyển sang tab "Bóng nổi", nằm ngay dưới phần chọn biểu tượng: dòng "Chế độ nghỉ" có công tắc bên phải; bật thì hiện hai thanh trượt "Làm mờ sau" và "Độ mờ khi nghỉ" (dùng chung khoá `edge_sidebar_rest_*`).
- `EdgeSidebarPrefs`: bỏ `stripLengthPercent`; thêm `edge_sidebar_handle_length` (24–240dp, mặc định 72), `edge_sidebar_handle_thickness` (2–16dp, mặc định 4), `edge_sidebar_position` (0–100%, mặc định 50), `edge_sidebar_border` / `edge_sidebar_border_color` / `edge_sidebar_border_opacity`, và bộ khoá chế độ ngang `edge_sidebar_landscape`, `edge_sidebar_landscape_length`, `edge_sidebar_landscape_strip`.
- `EdgeSidebar`: dải chạm cao bằng chiều dài nút + 20dp; nút vẽ đơn sắc, có viền tuỳ chọn; cửa sổ đặt theo `positionPercent` (mép trên = 0, mép dưới = 100) nên kéo vị trí là nút chạy theo; `applyPosition()` cập nhật ngay khi kéo thanh trượt dọc. Đăng ký `ComponentCallbacks` để dựng lại nút khi xoay máy; chế độ ngang dùng chiều dài/vùng chạm riêng và nút nằm giữa mép.
- `EdgeSidebarSettingsActivity`: thứ tự mới — bật/tắt, hành động khi kéo, Kích thước và vị trí (mép, "Di chuyển vị trí" mở bảng nổi có thanh trượt dọc ở giữa màn hình, chiều dài nút, độ dày nút, độ dày vùng bắt chạm), Màu và viền (màu nút + công tắc viền + màu viền, độ trong suốt viền nằm trong bảng chọn màu), Chế độ ngang (công tắc + chiều dài và vùng chạm khi ngang). Bỏ thẻ "Tự làm mờ".

## 2026-12-20 (4) — Gộp thanh bên vào một file + thêm màu

- Gộp `EdgeSidebarPrefs.kt` + `EdgeSidebar.kt` + `EdgeSidebarSettingsActivity.kt` thành một file `EdgeSidebar.kt` (prefs, config, component, host, màn hình cài đặt). Xoá hai file cũ; tên activity giữ nguyên nên manifest không đổi.
- Thêm khoá màu dải: `edge_sidebar_color` (mặc định `#18293D`) và `edge_sidebar_color_opacity` (mặc định 80%). Dùng `PanelColorPicker` như các mục khác.
- Cài đặt gọn còn: bật/tắt, hành động khi kéo, mép, chiều dài, độ dày, màu, tự làm mờ (bật, số giây, độ mờ).

## 2026-12-20 (3) — Sửa hộp "Cài đặt chuông"

- `GlassDialogs.sheet()` / `sheetOverlay()` có tham số `glyph`: hộp hiện icon của tính năng thay cho ảnh bóng nổi. Hộp "Cài đặt chuông" và "Bố cục âm lượng tùy chỉnh" dùng glyph `bell`.
- `RingerPresetDialog`: bỏ nút ✕ ở cả hai hộp; hộp bố cục âm lượng chỉ còn nút ✓. Ba nút chế độ chuông giữ nguyên kiểu chip nhưng được căn giữa dòng.

## 2026-12-20 (2) — Thanh bên thành nút gán hành động, bỏ bảng

### Yêu cầu
- Bỏ toàn bộ bảng thanh bên; chỉ giữ nút. Gộp cài đặt vào một chỗ, bớt mục trùng.
- Thanh bên vẫn có công tắc bật/tắt, nhưng không tạo bảng: nó gán một hành động, dùng chung danh sách hành động với mục "Thao tác và cử chỉ".
- Kéo nút để chạy hành động đã gán. Nếu hành động mở giao diện của bóng nổi (bảng tiện ích, menu vòng, bảng mở rộng, thanh độ sáng) thì nút tạm ẩn đến khi giao diện đó đóng.
- Thanh bên chạy độc lập với bóng nổi: vẫn hiện khi bóng nổi tắt.
- Nút nằm sát mép, cách mép tối đa 1dp để tránh kéo trượt.

### Thay đổi trong mã
- `EdgeSidebarPrefs.kt`: viết lại gọn — chỉ còn bật/tắt, mép, chiều dài, độ dày, hành động đã gán và chế độ nghỉ. Bỏ toàn bộ khoá bảng, mờ, tỉ lệ, trang, màu dải. Hằng `STRIP_GAP_DP = 1`.
- `EdgeSidebar.kt`: viết lại thành một cửa sổ overlay duy nhất (dải chạm). Kéo ngang vào ≥ 24dp thì gọi `ActionDispatcher.dispatch` với hành động đã gán; vuốt dọc trả lại màn hình. Bỏ `EdgeSidebarState`, `EdgeSidebarItem`, bảng, thanh công cụ sửa.
  - `EdgeSidebarHost.sync()` tự khởi động `FloatBallService` bằng `ACTION_SYNC_OVERLAYS` khi chỉ thanh bên bật, nên không phụ thuộc bóng nổi.
  - `EdgeSidebarHost.setCovered()` ẩn/hiện nút.
- `FloatBallService.kt`: thêm `ACTION_SYNC_OVERLAYS` (bật/dừng service chỉ vì thanh bên); `refreshFloatBallCloseState()` gọi `EdgeSidebarHost.setCovered(this, overlaySurface != NONE)`; `keepFloatBallAvailable()` chỉ `stopSelf()` khi cả bóng nổi và thanh bên đều tắt.
- `EdgeSidebarSettingsActivity.kt`: một màn hình gọn — bật/tắt, hành động khi kéo (cùng bộ chọn hành động của cử chỉ, có bước phụ cho ẩn bóng nổi, điều hướng, lối tắt nâng cao, chuông, xoay 360, mở app/lối tắt), mép trái/phải, chiều dài, độ dày, chế độ nghỉ. Bỏ ba dòng/hộp cài đặt bảng cũ.
- `WidgetPickerActivity.kt`: thêm đích `ACTION_PICKER_EDGE_SIDEBAR`, lưu qua `EdgeSidebarPrefs.setAction`.
- `SettingsScreen.kt`: mô tả dòng "Thanh bên" đổi thành "Kéo dải ở mép để chạy hành động đã gán".
- `BootReceiver.kt`: khởi động lại service cho thanh bên sau khi khởi động máy khi bóng nổi tắt.

## 2026-12-20 — Thanh bên (Edge Sidebar) + mặc định bóng nổi 40dp / nền 30%

### Yêu cầu
- Bóng nổi mới cài: kích thước 40dp, nền mặc định trong suốt 30%.
- Thêm mục "Thanh bên" ở tab Hành động và bảng ngoài trang chủ cài đặt, có công tắc bật/tắt nhanh; nhấn vào mở cài đặt thanh bên.
- Component thanh bên kéo từ mép màn hình: vùng chạm 20–24dp, theo ngón tay (progress 0→1), nền mờ (scrim) theo tiến độ, chạm nền để đóng, snap theo 50% hoặc vuốt nhanh, không chặn thao tác giữa màn hình, nhẹ pin/RAM.
- Cài đặt thanh bên gồm 3 dòng: (1) vị trí nút — mép, kích thước, độ dày, màu kèm thanh trong suốt; (2) chế độ nghỉ chuyển từ bóng nổi sang, có thanh trong suốt riêng cho đường vạch / viền / nền; (3) khu vực bảng — phạm vi hiển thị, hiệu ứng mờ, phạm vi mờ, hiện tên app, hiện lối tắt, tỉ lệ bảng, mở cài đặt bảng tiện ích.
- Kéo từ mép lần 2 chuyển sang bảng kế tiếp (nếu có); đang mở mà kéo từ mép vào thì vào/ra chế độ sửa nhanh; công cụ sửa nằm đối diện nút kéo.

### Thay đổi trong mã
- `AssistiveCore.kt`: `floatBallSize` mặc định 52 → 40; `floatBallBackgroundEnabled` mặc định true; `floatBallBackgroundColor` mặc định alpha 30% (hằng `DEFAULT_FLOAT_BALL_BACKGROUND_OPACITY`).
- `EdgeSidebarPrefs.kt` (mới): toàn bộ khoá của thanh bên (mép, dải chạm, bảng, mờ, tỉ lệ, trang tuỳ chỉnh, chế độ nghỉ) + `config()` trả `EdgeSidebarConfig`.
- `EdgeSidebar.kt` (mới): component tái dùng.
  - `EdgeSidebarConfig` + `EdgeSidebarState` (state tách khỏi UI) + `EdgeSidebar` (3 cửa sổ overlay: dải chạm, bảng, thanh công cụ sửa) + `EdgeSidebarHost` (giữ một bản duy nhất, `sync()` có debounce 140ms).
  - Kéo: chỉ tiêu thụ cử chỉ ngang rõ ràng; vuốt dọc trả lại màn hình; snap theo 50% hoặc vuốt nhanh (<260ms).
  - Scrim = `FLAG_DIM_BEHIND` với `dimAmount = progress × 0.42`; chạm ngoài (`ACTION_OUTSIDE`) đóng bảng.
  - Mờ dùng `setBlurBehindRadius` của hệ thống (Android 12+), không chụp màn hình.
- `EdgeSidebarSettingsActivity.kt` (mới): 3 dòng như yêu cầu, mỗi dòng mở hộp `GlassDialogs` có nút ✕.
- Sửa lỗi biên dịch CI: `EdgeSidebar.kt` dùng `ScrollView.LayoutParams` — Kotlin không kế thừa lớp lồng của lớp cha Java, nên đổi sang `FrameLayout.LayoutParams` (ScrollView là FrameLayout).
- `SettingsScreen.kt`: thêm dòng "Thanh bên" (tab Hành động) có công tắc nhanh.
- `FloatBallService.kt`: `onCreate()` gọi `EdgeSidebarHost.sync(this)`, `onDestroy()` gọi `release()`.
- `FloatBallSettingsActivity.kt`: bỏ lựa chọn "Thanh cạnh viền" khỏi Chế độ nghỉ của bóng nổi; nếu đang lưu chế độ đó thì tự chuyển về "Mờ dần".
- `AndroidManifest.xml`: thêm `.EdgeSidebarSettingsActivity`.

### Lưu ý
- Chưa biên dịch (máy không có `java`) và chưa chạy trên máy; mới kiểm ngoặc cân bằng và XML hợp lệ.
- Bảng thanh bên hiện là lưới ứng dụng (4 cột, 16 ô/trang) + ô lối tắt mở cài đặt thanh bên; bố cục sửa nhanh gồm thêm/xoá/di chuyển, tỉ lệ đổi trong cài đặt.
- Xoay màn hình không tự dựng lại bảng; mở cài đặt thanh bên hoặc bật/tắt công tắc sẽ gọi `sync()` để dựng lại.

# Panels Assistive v0.3.0

## 2026-12-20 — Bóng nổi: gộp mục Trợ năng, bỏ ẩn cạnh, hộp báo lỗi mờ mới

### Yêu cầu
- "Mức hiển thị bóng nổi" chuyển từ Cài đặt nâng cao sang tab Cài đặt bóng nổi, vào khu cuối bảng (vùng Trợ năng).
- "Tự ẩn khi mở toàn màn hình" cũng chuyển xuống khu Trợ năng đó.
- Bỏ vài dòng trong tab bóng nổi vì Chế độ nghỉ đã làm việc này (ẩn cạnh).
- Hộp báo khi không bật được mờ: nhỏ hơn, cùng kiểu thiết kế app; nội dung "Không thể bật mờ" / "Đã tự động tắt." / gợi ý thử chế độ kích hoạt mờ khác; dưới là công tắc làm mờ (đang tắt, bật lại được), rồi dòng "Chọn chế độ kích hoạt mờ" mở tab Hiệu ứng; góc trên phải có nút ✕.

### Thay đổi trong mã
- `GlassDialogs.kt`: `sheet()`/`sheetOverlay()` thêm tham số `closeButton` (nút ✕ ở góc trên phải); `Sheet.widthFraction` cho hộp nhỏ hơn.
- `AdvancedSettingsActivity.kt`: bỏ `accessibilityBallCard()`, `selectFloatBallDisplayMode()` và lời gọi trong `render()`.
- `FloatBallSettingsActivity.kt`:
  - Thêm `accessibilityCard()` cuối tab bóng nổi: chọn mức hiển thị (tự động theo Trợ năng / chỉ trên ứng dụng khác) + công tắc "Tự ẩn khi mở toàn màn hình"; `selectFloatBallDisplayMode()` chuyển sang đây.
  - `behaviorCard()` chỉ còn Khởi động cùng máy và Bám cạnh.
  - Bỏ `edgeHideCard()`, `orientationSection()`, `edgeSliderBlock()`, `edgeValueText()` (thanh cạnh đã nằm trong Chế độ nghỉ); giữ công tắc "Tự động lật" ở `mirrorCard()`.
  - `onResume()` gọi `AppPrefs.syncFloatBallDisplayMode()`.
- `FloatBallService.kt`: `promptBlurModeFallback()` dùng `GlassDialogs.sheetOverlay(...)` nhỏ (0,78 bề ngang) thay `AlertDialog`: tiêu đề, "Đã tự động tắt.", gợi ý, công tắc `popup_blur`, dòng chọn chế độ mờ mở `EffectsSettingsActivity`, nút ✕. Mờ bị tắt tự động (`setPopupBlurEnabled(false)`) khi hộp hiện.
- `strings.xml` / `values-vi/strings.xml`: thêm `blur_fail_title`, `blur_fail_auto_off`, `blur_fail_hint`, `blur_fail_choose_mode`.

### Lưu ý
- Khoá `float_ball_edge_hide_*` không còn giao diện; giá trị đã lưu vẫn được dịch vụ đọc.
- Chưa biên dịch (máy không có `java`); chỉ kiểm ngoặc cân bằng và XML hợp lệ.

## 2026-12-20 — Chế độ chuông: chip icon như Bảng mở rộng, "Bố cục âm lượng tùy chỉnh" thành hộp nổi

### Yêu cầu
- Các chế độ chuông trong hộp chọn phải khớp và đồng bộ với Bảng mở rộng (icon bell / vibrate / bell-off, không phải danh sách chữ).
- Mục cố định âm lượng đổi tên thành "Bố cục âm lượng tùy chỉnh", icon chuông có bánh răng ở góc dưới bên trái.
- Nhấn vào mục đó không mở tab chỉnh riêng nữa, mà hiện hộp nổi kiểu bảng tiện ích: 4 thanh trượt dọc, nút chọn chế độ chuông, dưới cùng là ✕ và ✓; hạn chế chữ, dùng icon.

### Thay đổi trong mã
- Thêm `RingerPresetDialog.kt`:
  - `choose()`: hộp chọn gồm 3 chip icon chế độ chuông (cùng kiểu pill của `ringerModePill` trong Bảng mở rộng) và hàng "Bố cục âm lượng tùy chỉnh" với icon chuông + bánh răng ghép ở góc dưới trái.
  - `edit()`: hộp nổi 4 thanh trượt dọc (SeekBar xoay 270°, icon music / phone / alarm-clock / bell, số % nhỏ bên dưới), chip chế độ chuông, nút ✕ (huỷ) và ✓ (lưu, áp dụng ngay và trả mã hành động).
  - Giá trị trượt lấy từ preset đã lưu, nếu chưa có thì lấy mức âm lượng hiện tại của máy.
- `GestureSettingsActivity.kt`: `pickRingerPreset()` gọi `RingerPresetDialog.choose()`; bỏ `pendingRingerPresetCommit`, `REQUEST_RINGER_PRESET` và nhánh xử lý kết quả trong `onActivityResult`.
- Xoá `RingerPresetActivity.kt` và khai báo activity này trong `AndroidManifest.xml`.
- `strings.xml` / `values-vi/strings.xml`: `ringer_preset_custom` = "Custom volume layout" / "Bố cục âm lượng tùy chỉnh".

### Kiểm tra
- Ngoặc `{}`/`()` cân bằng ở `RingerPresetDialog.kt` và `GestureSettingsActivity.kt`; strings XML hợp lệ; không còn tham chiếu `RingerPresetActivity`.
- Chưa biên dịch, chưa chạy trên máy (máy không có `java`).

## 2026-12-19 — Menu vòng trống: bỏ hộp thoại, thay bằng một nút + để thêm nhanh

### Yêu cầu
- Bỏ hộp thoại "Chưa gán hành động" khi mở menu vòng lúc chưa có lối tắt/hành động.
- Thay vào đó hiện một nút nổi cạnh bóng nổi, là icon `+`, nhỏ gọn, đồng bộ kiểu thiết kế trong app, để thêm nhanh.
- Menu vẫn như bình thường: chỉ có đúng một nút tạm là dấu `+`, sau khi thêm hành động đầu tiên thì hiện bình thường. Nhấn giữ bóng nổi khi đó vẫn vào cài đặt menu.

### Thay đổi trong mã
- `FloatBallService.kt`:
  - Xoá `showRadialMenuEmptyDialog()`; thêm `radialMenuShownSlots()` trả về ô đang có, nếu tất cả còn trống thì trả về 10 ô với một `RadialMenuItem` tạm `radial_quick_add` ở ô giữa vòng trong.
  - `showRadialMenu()` không thoát sớm nữa: menu mở với một nút `plus` (Lucide) trên nền kính tròn mờ nhẹ, cùng cỡ và cùng kiểu mờ với các nút khác.
  - Chạm nút này gọi `openRadialQuickAdd()`: đóng menu rồi mở `WidgetPickerActivity` với đích `ACTION_PICKER_RADIAL`; hành động đầu tiên vào ô giữa vòng trong qua `addRadialMenuItem()`.
  - `repositionRadialMenu()` dùng `radialMenuShownSlots()` để kéo bóng nổi khi menu chỉ có nút `+` vẫn chạy đúng.

### Tệp thay đổi
- `PROJECT_MASTER_NOTE.md`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`

### Kiểm chứng
- Ngoặc `{`/`}` và `(`/`)` cân bằng trong `FloatBallService.kt`; không còn tham chiếu `showRadialMenuEmptyDialog`.
- Chưa biên dịch (máy không có JDK/Android SDK). Trên máy cần xem: xoá hết ô menu rồi mở menu — hiện một nút `+` cạnh bóng, không có hộp thoại; chạm `+` — mở bộ chọn; chọn một hành động — menu hiện nút đó ở ô giữa vòng trong; nhấn giữ bóng nổi khi đó — vào cài đặt menu vòng.

## 2026-12-19 — Menu vòng: trả lại nền mờ từng nút, giới hạn 10 ô và tự căn đều từng hàng

### Yêu cầu
- Cách làm mờ mới làm mất mờ của toàn bộ nút, nên trả lại kiểu mờ cũ: mỗi nút một cửa sổ mờ riêng.
- Giới hạn còn 10 ô: vòng ngoài 6 ô, vòng trong 4 ô, để mọi nút đều có mờ.
- Tối ưu lại khoảng cách; mỗi hàng tự căn đều và lấy giữa: hàng 6 ô mà chỉ bật 5 ô thì 5 ô đó dãn đều quanh giữa. Hai hàng căn độc lập, hàng nào thiếu thì hàng đó tự cân lại.

### Thay đổi trong mã
- `AssistiveCore.kt`:
  - `RADIAL_MENU_MAX_ITEMS = 10`, `RADIAL_MENU_OUTER_SLOTS = 6`, `RADIAL_MENU_INNER_SLOTS = 4`.
  - `radialMenuSlots()` đọc dữ liệu đã lưu; mảng 12 ô của kiểu cũ được chuyển qua `migrateRadialSlots()` sang 6 + 4 (ô cũ không còn chỗ thì nhét vào ô trống đầu tiên). `legacyRadialSlots()` dùng `LEGACY_INNER_SLOTS` để không ghi quá mảng.
  - `addRadialMenuItem()` chọn ô theo thứ tự giữa ra trong từng hàng: vòng trong 7, 8, 6, 9 rồi vòng ngoài 2, 3, 1, 4, 0, 5.
- `FloatBallService.kt`:
  - Trả lại `showRadialActionButton()` và `radialButtonBackdrop()`: mỗi nút là một `Dialog` nhỏ, `applyPopupBlur()` làm mờ nền cửa sổ đó; ảnh chụp cắt sẵn chỉ dùng khi chọn "Dùng Trợ năng" (`blurScreenshotFallbackNeeded()`).
  - Bỏ `radialPlate()` và `radialPlateCorner()`; nút không còn nằm trong cửa sổ menu khi bật mờ từng nút.
  - `repositionRadialMenu()` di chuyển từng cửa sổ nút khi kéo bóng nổi (nhánh không mờ thì dời từng con trong cửa sổ menu).
  - `computeRadialLayout()`: bán kính trong đủ chỗ 4 ô cách nhau một cung, bán kính ngoài = bán kính trong + một cung (và đủ 6 ô); `halfSpan` cố định 74°. `placeRing()` dãn đều các ô đang bật của riêng hàng đó trên cả cung, ô đơn lẻ nằm giữa.
- `values/strings.xml`, `values-vi/strings.xml`: `radial_menu_max_items` còn 10 hành động (6 ngoài, 4 trong); `radial_menu_layout_hint` ghi 6 ô/4 ô và việc tự căn lại hàng thiếu.

### Tệp thay đổi
- `PROJECT_MASTER_NOTE.md`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-vi/strings.xml`

### Kiểm chứng
- Ngoặc `{`/`}` cân bằng trong `FloatBallService.kt` và `AssistiveCore.kt`; không còn tham chiếu `radialPlate`.
- Máy không có JDK/Android SDK nên chưa biên dịch — cần build trên GitHub. Trên máy cần xem: đủ 10 nút đều mờ; tắt bớt ô thì hàng đó dãn đều quanh giữa, hàng kia không đổi; kéo bóng nổi khi menu mở thì menu và các nút đi theo; ô đã lưu từ bản 12 ô vẫn còn hành động.

## 2026-12-19 — Nút thêm trong hộp sửa bảng, thông báo khôi phục gọn 5 giây và mặc định đóng bảng trước

### Yêu cầu
- Trong chế độ sửa bảng, khi mở rộng hộp công cụ có thêm nút “+” để thêm widget/lối tắt/ứng dụng/lối tắt ứng dụng như nhấn giữ ô trống trên bảng; chọn “+” không tự thu nhỏ hộp, chỉ thu nhỏ khi chọn các chế độ sửa khác.
- Thông báo đã xoá mục gọn hơn, dùng biểu tượng thùng rác và nút biểu tượng khôi phục bên phải, hiển thị 5 giây.
- Khôi phục trả mục về đúng vị trí, độ lệch và kích thước (tỉ lệ) cũ; nếu chỗ cũ đã bị chiếm thì đặt cùng cột, cùng kích thước xuống hàng dưới còn chỗ; nếu không đặt được thì giữ mục ở trạng thái tạm ẩn đến hết 5 giây mới xoá hẳn. Trong 5 giây đó vẫn thêm/di chuyển mục khác bình thường.
- Chạm ngoài bảng mặc định là “Đóng bảng trước” cho cả ba loại bảng; đổi thứ tự lựa chọn trong Cài đặt nâng cao thành: Đóng bảng trước, Chạm ngoài để thao tác ngay, Đóng bằng nút bóng nổi.

### Thay đổi trong mã
- `FloatBallService.kt`:
  - Hộp công cụ sửa bảng thêm nút `plus` (`popupEditToolbarAdd`, `popupEditToolbarAddGlyph`); mở rộng xếp 5 nút, thu gọn chỉ còn nút chế độ đang chọn. Chọn “+” gọi `showPopupAddOptions(firstFreePopupCell())` và giữ hộp đang mở; trạng thái mở rộng được giữ khi trình chọn tạm ẩn bảng, chỉ đặt lại khi vào lại chế độ sửa.
  - `removePopupItem()` gọi `AppPrefs.restorePanelItem()` và chỉ vẽ lại bảng khi khôi phục thành công.
- `AssistiveCore.kt`: thêm `restorePanelItem()` trả mục về đúng vị trí/độ lệch/kích thước cũ nếu còn chỗ; nếu vướng thì thử cùng cột và kích thước ở các hàng dưới; không đủ chỗ thì trả `false`. Đổi mặc định `outsidePanelAction()` và fallback theo từng bảng sang `OUTSIDE_PANEL_CLOSE_FIRST`.
- `PanelEditDialogs.kt`: `showUndoNotice()` dùng biểu tượng `trash-2` và nút tròn `rotate-ccw`, khung `WRAP_CONTENT` ở giữa dưới, thời hạn 5 giây; `onUndo` trả `Boolean`, chỉ đóng thông báo khi khôi phục được, nếu không thì để thông báo hết giờ và xoá hẳn.
- `WidgetPanelSettingsActivity.kt`: `removeItem()` dùng `restorePanelItem()` và giữ thông báo nếu chưa khôi phục được.
- `AdvancedSettingsActivity.kt`: đổi thứ tự ba lựa chọn chạm ngoài bảng.
- `values/strings.xml`, `values-vi/strings.xml`: thêm `restore_item`.

### Tệp thay đổi
- `PROJECT_MASTER_NOTE.md`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/java/com/manh/panelsassistive/PanelEditDialogs.kt`
- `app/src/main/java/com/manh/panelsassistive/AdvancedSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetPanelSettingsActivity.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-vi/strings.xml`

### Kiểm chứng
- XML hợp lệ; `git diff --check` sạch cho các tệp vừa sửa; máy không có JDK/Android SDK nên chưa biên dịch APK — cần đưa lên GitHub để build.
- Trên máy: vào sửa bảng, mở hộp công cụ, bấm “+” — chọn được loại mục và thêm vào bảng, hộp vẫn mở khi huỷ; chọn chế độ sửa khác — hộp thu nhỏ. Xoá một mục — thông báo nhỏ có thùng rác và nút khôi phục 5 giây; khôi phục khi chỗ trống — về đúng chỗ/kích thước; thêm mục khác chiếm chỗ rồi khôi phục — mục xuống hàng dưới cùng kích thước; hết 5 giây không khôi phục — mục bị xoá hẳn. Kiểm tra Cài đặt nâng cao → Khi chạm ngoài bảng có thứ tự mới và mặc định “Đóng bảng trước”.

## 2026-12-19 — Sửa bảng: chạm ngoài không đóng, bóng nổi thoát sửa trước và tối ưu bóng tạm

### Yêu cầu
- Khi mở bảng tiện ích trong chế độ chỉnh sửa, chạm ngoài phạm vi bảng không đóng bảng.
- Trong chế độ sửa, chạm lần 1 vào bóng nổi chỉ tắt chế độ sửa (lưu thay đổi trước) và trở lại bảng tiện ích bình thường; chạm lần nữa vào bóng nổi hoặc chạm ngoài bảng khi đó mới đóng bảng.
- Bảng mở rộng (và thanh độ sáng) không gọi bóng nổi tạm thời khi đang tắt bóng nổi; chỉ bảng tiện ích và menu vòng dùng bóng tạm.

### Thay đổi trong mã
- `FloatBallService.kt`:
  - Thêm `enterPanelEditMode()`, `exitPanelEditMode()` và `applyWidgetPanelOutsidePolicy()`: khi vào sửa bảng, cửa sổ bảng nhận chạm (touch-modal, bỏ `FLAG_NOT_FOCUSABLE`/`FLAG_NOT_TOUCH_MODAL`) và tắt `setCanceledOnTouchOutside` để chạm ngoài không đóng bảng, không lọt xuống ứng dụng phía sau; khi thoát sửa, khôi phục chính sách chạm ngoài theo cài đặt và vẽ lại bảng từ dữ liệu đã lưu.
  - `handleTap()`: nếu đang sửa bảng thì gọi `exitPanelEditMode()` rồi thoát; lần chạm sau mới đóng bảng theo cơ chế hiện có. `longPressRunnable` dùng hai hàm vào/thoát sửa.
  - `panelSwipeListener`: bỏ qua `ACTION_OUTSIDE` khi đang sửa bảng. `onDismissListener` gọi `PanelEditDialogs.dismissMove()` và đặt lại `popupEditModeKind`.
  - Thêm `overlayNeedsTemporaryBall()` (chỉ `WIDGETS` và `RADIAL`) và `releaseTemporaryBallForOverlay()`; `showExpansionPanel()`, `showBrightnessSlider()` bỏ `showBallForOverlay()` và nhả bóng tạm; `keepFloatBallAvailable()` chỉ hiện bóng tạm cho hai loại bảng trên; `ACTION_REFRESH_WIDGETS` chỉ gọi `showBallForOverlay()` khi bảng tiện ích đang mở.

### Tệp thay đổi
- `PROJECT_MASTER_NOTE.md`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`

### Kiểm chứng
- `git diff --check` sạch; chưa biên dịch APK (không có JDK/Android SDK) — cần đưa lên GitHub để build.
- Trên máy: mở bảng tiện ích, nhấn giữ bóng để vào sửa bảng — thử chạm ngoài bảng, bảng vẫn mở và không bấm vào app phía sau; chạm bóng lần 1 — thoát sửa, bảng vẫn mở bình thường; chạm bóng lần 2 hoặc chạm ngoài bảng (ở chế độ chạm ngoài cho phép đóng) — bảng đóng. Tắt bóng nổi, mở bảng mở rộng / thanh độ sáng bằng phím tắt — không có bóng tạm; mở bảng tiện ích / menu vòng — có bóng tạm và mất khi đóng.

## 2026-12-19 — Đổi mục đích di chuyển không cần đóng bảng di chuyển

### Yêu cầu
- Trong chế độ sửa bảng, khi bảng di chuyển của một widget đang mở, chạm nút di chuyển của widget khác thì chuyển ngay sang di chuyển widget đó, không cần bấm dấu × đóng rồi chạm lại.
- Tên trên bảng di chuyển đổi theo widget mới.
- (Phần tự ẩn toàn màn hình đã tự hiện lại khi thoát toàn màn hình và ẩn lại ở lần toàn màn hình sau — giữ nguyên.)

### Thay đổi trong mã
- `PanelEditDialogs.kt`: `showMove()` dùng lại hộp thoại đang mở — nếu đã mở thì chỉ đổi tiêu đề và hàm `onMove`; lưu `moveDialog`, `moveDialogTitle`, `moveDialogOnMove`, xoá khi hộp thoại đóng. Bỏ lớp mờ và thêm `FLAG_NOT_TOUCH_MODAL` để chạm ra ngoài hộp thoại vẫn tới nút di chuyển của widget khác. Thêm `dismissMove()`. Áp dụng cho cả bảng sửa nổi và trình sửa xem trước vì cùng gọi `showMove()`.
- `FloatBallService.kt`: `removePopup()` gọi `PanelEditDialogs.dismissMove()` để đóng bảng di chuyển khi bảng tiện ích đóng.

### Tệp thay đổi
- `PROJECT_MASTER_NOTE.md`
- `app/src/main/java/com/manh/panelsassistive/PanelEditDialogs.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`

### Kiểm chứng
- `git diff --check` sạch; chưa biên dịch APK (không có JDK/Android SDK) — cần đưa lên GitHub để build.
- Trên máy: mở bảng tiện ích, bật sửa bảng, chạm nút di chuyển của widget A — bảng di chuyển hiện tên A; chạm nút di chuyển của widget B — bảng đổi tên B và mũi tên di chuyển B; bấm × — bảng đóng.

## 2026-12-19 — Tự ẩn khi toàn màn hình và thông báo tạm ẩn

### Yêu cầu
- Thêm công tắc “Tự ẩn khi mở toàn màn hình” trong cài đặt bóng nổi để khi xem video / dùng ứng dụng toàn màn hình không bị bóng nổi che.
- Thông báo tạm ẩn bóng nổi: “Đã tạm ẩn [30] phút, tự hiện lúc [giờ:phút]. Nhấn vào thông báo để hủy chế độ ẩn.” Thông báo xoá được như thông báo thường.
- Khi bật tự ẩn toàn màn hình và đang ở toàn màn hình: hiện thông báo “Đang tạm ẩn ở chế độ toàn màn hình”. Bấm thông báo để tạm thời mở lại lần này (lần toàn màn hình sau ẩn lại). Có nút “Tắt tự ẩn toàn màn hình” dưới thông báo để tắt hẳn tính năng.
- Thông báo đặt ở nhóm “Thông báo khác” (kênh `panels_other`), không trộn vào kênh “ứng dụng hoạt động nền”.

### Thay đổi trong mã
- `AssistiveCore.kt`:
  - `AppPrefs`: thêm khóa `float_ball_auto_hide_fullscreen`, `floatBallAutoHideFullscreen()`, `setFloatBallAutoHideFullscreen()`.
  - `PanelsAccessibilityEnvironment`: theo dõi trạng thái toàn màn hình theo sự kiện bằng `service.windows` — cửa sổ ứng dụng đang focus phủ kín màn hình và không có cửa sổ thanh trạng thái; bỏ qua ứng dụng của chính Panels. Thêm `isFullscreen()`; `blockedPackage` hoặc trạng thái toàn màn hình đổi thì báo cho listener.
- `FloatBallService.kt`:
  - `onEnvironmentChanged()` gọi `syncFullscreenState()` rồi `applyEnvironment()`; thêm `syncFullscreenState()`, `fullscreenHidesBall()`, các cờ `fullscreenActive`, `fullscreenShowOnce`, `fullscreenNoticeShown` (đặt lại khi thoát toàn màn hình).
  - Thêm thông báo `showHideNotification()` (kênh `Other`, id 42) và `showFullscreenNotification()` (kênh `Other`, id 43, có nút tắt tự ẩn); thêm `cancelHideNotification()`, `cancelFullscreenNotification()`, `cancelBallNotifications()`.
  - Thêm hành động `ACTION_CANCEL_HIDE` (xóa thời gian tạm ẩn, hiện bóng lại), `ACTION_FULLSCREEN_SHOW_ONCE` (mở lại lần này), `ACTION_DISABLE_FULLSCREEN_HIDE` (tắt công tắc tự ẩn toàn màn hình).
  - `hideFloatBall()` lưu mốc hết hạn, hiện thông báo tạm ẩn; hết giờ hoặc bật bóng lại thì xoá thông báo. `applyEnvironment()`, `showFloatBall()`, `showBallForOverlay()`, `bringFloatBallToFront()`, `keepFloatBallAvailable()` tôn trọng `fullscreenHidesBall()`.
  - `ACTION_UPDATE_FLOAT_BALL` gọi thêm `syncFullscreenState()` để công tắc trong cài đặt có hiệu lực ngay; `onCreate()` chạy `onEnvironmentChanged()` một lần để nhận trạng thái toàn màn hình có sẵn; `onDestroy()` và `ACTION_STOP` xoá thông báo.
- `FloatBallSettingsActivity.kt`: thêm công tắc “Tự ẩn khi mở toàn màn hình” trong thẻ “Hành vi” (giữa mục ghim cạnh và hết thẻ).
- `values/strings.xml`, `values-vi/strings.xml`: thêm chuỗi cho công tắc, thông báo tạm ẩn và thông báo toàn màn hình.

### Tệp thay đổi
- `PROJECT_MASTER_NOTE.md`
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallSettingsActivity.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-vi/strings.xml`

### Kiểm chứng
- XML hợp lệ; `git diff --check` sạch cho các tệp vừa sửa; máy không có JDK/Android SDK nên chưa biên dịch APK — cần đưa lên GitHub để build.
- Trên máy: bật “Tự ẩn khi mở toàn màn hình” (có bật trợ năng Panels và quyền thông báo), mở video toàn màn hình — bóng ẩn, có thông báo; bấm thông báo — bóng hiện lại lần này, thoát vào lại toàn màn hình — bóng ẩn lại; bấm nút “Tắt tự ẩn toàn màn hình” — bóng hiện lại và công tắc tắt. Dùng hành động “Tạm ẩn bóng nổi” — có thông báo kèm giờ tự hiện, bấm thông báo — bóng hiện lại ngay; vuốt xoá thông báo bình thường.

## 2026-12-18 — Hộp công cụ theo cỡ bóng và bóng nổi tạm thời khi tắt bóng nhưng dùng phím tắt

### Yêu cầu
- Hộp công cụ sửa bảng có chiều ngang bằng bóng nổi; nút và biểu tượng nhỏ hơn một chút, tự đổi theo kích thước bóng nổi.
- Khi bóng nổi đang tắt nhưng người dùng gọi chức năng bằng phím tắt / ô nhanh (bảng tiện ích, bảng mở rộng, menu vòng cung, thanh độ sáng), bóng nổi tạm thời hiện lên để dùng các thao tác tương ứng; đóng chức năng đó (kể cả chạm ngoài vùng) thì bóng nổi tự tắt lại, không đổi công tắc bóng nổi của người dùng.

### Thay đổi trong mã
- `FloatBallService.kt`:
  - Thêm `panelEditToolbarMetrics()`: bề rộng hộp = kích thước bóng hiện tại; đệm = cỡ bóng/10 (tối thiểu 3dp); nút = cỡ bóng − 2 đệm (nhỏ hơn bóng một chút); mũi tên = 40% nút; biểu tượng = 46% nút; khoảng cách = cỡ bóng/18.
  - `showPanelEditToolbar()`, `refreshPanelEditToolbar()`, `updatePanelEditToolbarPosition()` dùng số đo trên, thêm `popupEditToolbarGlyphs`, tự tính lại khi kích thước bóng đổi.
  - Thêm `temporaryFloatBall` và `showBallForOverlay()`: khi bóng nổi đang tắt, vẫn dựng bóng tạm (kể cả đang tạm ẩn) cho các chức năng gọi qua `ACTION_SHOW_POPUP`, `showExpansionPanel()`, `showRadialMenu()`, `showBrightnessSlider()`, `ACTION_REFRESH_WIDGETS`.
  - `showFloatBall(ignoreHidden)` cho phép bỏ qua tạm ẩn cho bóng tạm; `bringFloatBallToFront()` cho phép bóng tạm lên trên bảng; `scheduleIdleMode()`, `armIdleTimer()`, `enterIdleMode()` giữ bóng tạm thức.
  - `keepFloatBallAvailable()`: bóng đang bật thì như cũ; bóng đang tắt thì giữ bóng tạm khi còn overlay mở, đóng hết thì gỡ bóng tạm và dừng dịch vụ. `removePopup()` gọi `keepFloatBallAvailable()` mỗi khi đóng bảng; hộp thoại `onDismiss` và `removeRadialMenu()` đã gọi sẵn; `launchExpansionShortcut()` giữ dịch vụ/bóng tạm khi chuyển giữa các chức năng rồi tự dọn sau 1,2 giây nếu không còn overlay.

### Tệp thay đổi
- `PROJECT_MASTER_NOTE.md`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`

### Kiểm chứng
- `git diff --check` sạch cho tệp vừa sửa; máy không có JDK/Android SDK nên chưa biên dịch APK — cần đưa lên GitHub để build.
- Trên máy: tắt bóng nổi, gán/ dùng phím tắt bảng tiện ích / menu vòng cung / bảng mở rộng / thanh độ sáng — bóng nổi hiện tạm; chạm ngoài hoặc đóng chức năng — bóng nổi mất lại, công tắc vẫn tắt. Đổi cỡ bóng trong cài đặt Bóng nổi rồi nhấn giữ bóng khi mở bảng — hộp rộng bằng bóng, nút nhỏ gọn theo cỡ bóng.

## 2026-12-18 — Hộp công cụ sửa bảng thu gọn theo chiều dọc và bóng nổi thức khi sửa bảng

### Yêu cầu
- Thanh công cụ ngang 4 nút quá to và vướng khi sửa bảng; làm lại thành hộp nhỏ dọc.
- Trên/ dưới bóng nổi là nút đang dùng (bút / x / tỉ lệ / di chuyển) kèm mũi tên hướng ra xa bóng; nhấn vào mở rộng đủ 4 nút theo chiều dọc, chọn xong tự thu lại và hiện đúng biểu tượng đang dùng.
- Hộp ở trên bóng thì mũi tên chỉ lên; khi bóng sát mép trên thì hộp ở dưới và mũi tên chỉ xuống.
- Hộp chỉ hiện trong chế độ sửa bảng; đóng bảng hoặc chạm ngoài bảng để đóng thì hộp đóng theo.
- Trong lúc sửa bảng, bóng nổi tạm thời không vào chế độ nghỉ (mờ / nấp cạnh / thanh cạnh).

### Thay đổi trong mã
- `FloatBallService.kt`:
  - Viết lại `showPanelEditToolbar()`: cột `LinearLayout` dọc rộng 56dp gồm mũi tên `chevron-up` / `chevron-down` (18dp) và 4 nút tròn 44dp (`pencil`, `x`, `expand`, `move`). Ban đầu thu gọn, chỉ nút đang chọn hiện; nút đang chọn hoặc mũi tên để mở rộng; chọn một nút thì đặt `popupEditModeKind`, gọi `populateWidgetList()` rồi thu gọn.
  - Thêm `popupEditToolbarExpanded`, `popupEditToolbarAbove`, `popupEditToolbarArrow`, `popupEditToolbarChoices`, `togglePanelEditToolbar()`; `refreshPanelEditToolbar()` đổi thứ tự mũi tên (trên/dưới), đổi hướng mũi tên và tính lại chiều cao cửa sổ; `updatePanelEditToolbarPosition()` lật trên/dưới theo vị trí bóng và chiều cao hiện tại.
  - Thêm `isPanelEditActive()`; `scheduleIdleMode()`, `armIdleTimer()`, `enterIdleMode()` bỏ qua chế độ nghỉ khi đang sửa bảng, và đánh thức bóng nếu đang nghỉ.
  - `longPressRunnable` (sau khi đổi chế độ sửa) và `removePopup()` gọi `scheduleIdleMode()`; `dialog.setOnDismissListener` gọi `removePanelEditToolbar()` và `scheduleIdleMode()` để chạm ngoài bảng đóng cả hộp.
- `app/src/main/res/values/strings.xml`, `values-vi/strings.xml`: thêm `panel_edit_toolbar_expand`, `panel_edit_toolbar_collapse`.

### Tệp thay đổi
- `PROJECT_MASTER_NOTE.md`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-vi/strings.xml`

### Kiểm chứng
- XML hợp lệ; kiểm tra diff các tệp vừa sửa; chưa biên dịch được APK trên máy (không có JDK/SDK) — cần đưa lên GitHub để build.
- Trên máy: nhấn giữ bóng khi bảng mở — hộp nhỏ hiện trên bóng với mũi tên lên và biểu tượng bút; nhấn vào để xổ 4 nút dọc, chọn “x” — hộp thu lại còn biểu tượng “x” và các mục chỉ hiện nút xoá; kéo bóng lên sát mép trên — hộp xuống dưới, mũi tên chỉ xuống; chạm ngoài bảng hoặc đóng bảng — hộp mất theo; để yên hơn thời gian nghỉ — bóng vẫn hiện nguyên, không mờ/nấp cạnh.

## 2026-12-18 — Hộp công cụ sửa bảng theo bóng nổi và nút về trang chủ

### Yêu cầu
- Khi bảng tiện ích đang mở, nhấn giữ bóng nổi vẫn vào chế độ sửa như cũ nhưng hiện thêm một hộp công cụ nhỏ giống thanh ghi âm nền nhanh.
- Hộp có 4 nút biểu tượng: bút (sửa toàn diện mọi thứ như cũ), x (chỉ xoá), tỉ lệ (chỉ đổi kích thước), di chuyển (chỉ di chuyển) — cùng biểu tượng với cài đặt.
- Hộp đi theo bóng nổi, mặc định nằm trên bóng nổi (không dịch bóng nổi xuống dưới); nếu bóng nổi ở sát trên cùng thì hộp lật xuống dưới. Bóng nổi bên dưới vẫn dùng để đóng chế độ này như cũ.
- Thêm nút tròn ở góc trên bên phải của mọi trang cài đặt; nhấn vào quay về tab trang chủ của ứng dụng (nơi có Hành động và cử chỉ, bảng tiện ích…).

### Thay đổi trong mã
- `FloatBallService.kt`:
  - Thêm `PopupEditMode { ALL, DELETE, RESIZE, MOVE }` và `popupEditModeKind` (mặc định `ALL`); `showPopupItemControls()` chỉ thêm nút xoá / đổi kích thước / di chuyển theo chế độ đang chọn.
  - Thêm cửa sổ overlay nhỏ `popupEditToolbar` (LinearLayout bo tròn, 4 nút tròn 44dp: `pencil`, `x`, `expand`, `move`; nút đang chọn tô xanh) bằng `WindowManager` với kiểu `overlayWindowType()`. `showPanelEditToolbar()`, `removePanelEditToolbar()`, `refreshPanelEditToolbar()`, `syncPanelEditToolbar()`.
  - `updatePanelEditToolbarPosition()` đặt hộp giữa theo bóng nổi, phía trên cách 8dp; nếu không đủ chỗ trên thì đặt dưới bóng nổi; gọi lại khi bóng nổi kéo/ngắm cạnh/đổi vị trí (`updateAttachedBallPosition`, `repositionFloatBall`).
  - `longPressRunnable` khi bảng đang mở: bật sửa thì chọn `ALL`, dựng lại lưới, đưa bóng nổi lên trước rồi hiện hộp; tắt sửa thì ẩn hộp. Ẩn hộp khi đóng bảng, gỡ bóng nổi, mở trình chọn widget; hiện lại khi bảng hiện lại.
- `GlassUi.kt`: thêm `homeButton(context)` (nút tròn 36dp biểu tượng `home`) và `openSettingsHome(activity)` mở `MainActivity` với cờ `EXTRA_OPEN_HOME` (`CLEAR_TOP | SINGLE_TOP`); `backBar()` tách vùng “Quay lại” và đặt nút trang chủ ở bên phải.
- `MainActivity.kt`: xử lý `EXTRA_OPEN_HOME` trong `onResume()` — chọn tab `ACTIONS_AND_PANELS`, xoá bộ nhớ cuộn và cuộn lên đầu.
- `WidgetPanelSettingsActivity.kt`, `BackgroundSettingsActivity.kt`: thêm nút tròn trang chủ ở góc trên bên phải tiêu đề (hai màn này không dùng `backBar`). Các màn dùng `backBar` (Cài đặt nâng cao, Thao tác và cử chỉ, Bóng nổi, Bảng mở rộng, Ghi âm nhanh, Hiệu ứng, Widget, Giao diện, Chỉnh sửa icon, Tìm kiếm vòng, Cửa sổ tự do, Lối tắt nâng cao, Nền bảng…) tự có nút này.

### Tệp thay đổi
- `PROJECT_MASTER_NOTE.md`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/GlassUi.kt`
- `app/src/main/java/com/manh/panelsassistive/MainActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetPanelSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/BackgroundSettingsActivity.kt`

### Kiểm chứng
- Soát mã tĩnh và soát diff; máy không có JDK/Android SDK nên chưa biên dịch APK; chạy GitHub Actions "Android build" sau khi đưa file lên để xác nhận.
- Trên máy: mở bảng tiện ích rồi nhấn giữ bóng nổi — hộp 4 nút hiện trên bóng nổi; thử lần lượt bút/x/tỉ lệ/di chuyển để xem đúng nút điều khiển trên từng mục; kéo bóng nổi và kéo sát mép trên để kiểm tra hộp đi theo và lật xuống; đóng bảng hoặc nhấn giữ lại để ẩn hộp; mở vài trang cài đặt và nhấn nút tròn góc trên bên phải để về tab trang chủ.

## 2026-12-18 — Chạm 3 lần vào cài đặt bảng, kéo sắp xếp bảng và 3 nút sửa riêng

### Yêu cầu
- Chạm bóng nổi 3 lần khi bảng tiện ích đang mở thì vào thẳng cài đặt bảng tiện ích, không mở hộp "Quản lý bảng" nữa và không cần từ 2 bảng trở lên.
- Bỏ tab/hộp quản lý bảng khi chạm 3 lần vì đã gộp vào cài đặt.
- Thêm công tắc bật/tắt mở nhanh cài đặt bảng (mặc định bật; tắt thì chạm 3 lần không vào nữa).
- Bảng chọn bảng ("Chọn bảng") có nút nhấn giữ để kéo sắp xếp lại thứ tự bảng xuất hiện, giống menu vòng.
- Trong bản xem trước bảng, khi nhấn nút sửa (bút chì) thì hiện thêm 3 nút bên dưới, tổng cộng 6 nút và 6 biểu tượng: di chuyển, đổi kích thước, xoá. Mỗi nút chỉ hiện chức năng riêng của nó.
- Xoá cơ chế nhấn giữ 3 nút cũ để mở chức năng; nhấn lại nút đang dùng hoặc nhấn lại nút sửa để đóng sửa và ẩn 3 nút dưới.

### Thay đổi trong mã
- `AssistiveCore.kt`: `AppPrefs` thêm khóa `quick_panel_settings` (mặc định `true`) với `quickPanelSettingsEnabled` / `setQuickPanelSettingsEnabled`.
- `FloatBallService.kt`: khi bảng đang mở, chạm 3 lần gọi `openPanelSettingsFromPopup()` — kiểm tra công tắc, đóng bảng, mở `WidgetPanelSettingsActivity` (kèm cờ bố cục ngang). Xoá `showPanelOrderDialog()` và mọi chỗ gọi hộp "Quản lý bảng"; không còn điều kiện phải có từ 2 bảng.
- `WidgetPanelSettingsActivity.kt`:
  - Hàng nút dưới bản xem trước đổi thành cột 2 hàng: hàng trên giữ 3 nút mắt / thêm / sửa; hàng dưới chỉ hiện khi đang sửa với 3 nút di chuyển (`move`), đổi kích thước (`expand`), xoá (`trash`).
  - Bỏ toàn bộ `setOnLongClickListener` trên 3 nút cũ. `toggleEditMode()`: nhấn nút sửa lần nữa khi đang sửa luôn tắt sửa; nhấn lại nút chế độ đang dùng cũng tắt sửa và ẩn hàng dưới.
  - Hộp "Chọn bảng": `showPanelPickerSheet()` dựng lại danh sách theo thứ tự mới; mỗi dòng có biểu tượng tay nắm `grip`, nhấn giữ để kéo (`startPanelRowDrag`, `ACTION_DROP`) rồi gọi `AppPrefs.movePanel()`, cập nhật lại danh sách và nhãn bảng đang chọn.
  - `settingsCard()`: thêm công tắc "Chạm 3 lần mở nhanh cài đặt bảng" kèm mô tả.
- `values/strings.xml`, `values-vi/strings.xml`: thêm chữ `quick_panel_settings`, `quick_panel_settings_description`.

### Tệp thay đổi
- `PROJECT_MASTER_NOTE.md`
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetPanelSettingsActivity.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-vi/strings.xml`

### Kiểm chứng
- Parse XML hai file chữ hợp lệ; soát mã tĩnh và tìm không còn `showPanelOrderDialog` / `manage_panels` trong `FloatBallService.kt`. Máy không có JDK/Android SDK nên chưa biên dịch APK; chạy GitHub Actions "Android build" sau khi đưa file lên để xác nhận.
- Trên máy: mở bảng tiện ích, chạm bóng nổi 3 lần khi chỉ có 1 bảng và khi có nhiều bảng — phải vào thẳng cài đặt bảng; tắt công tắc "Chạm 3 lần mở nhanh cài đặt bảng" rồi thử lại — không vào nữa; mở "Chọn bảng", nhấn giữ một dòng rồi kéo lên/xuống để đổi thứ tự và kiểm tra thứ tự bảng khi mở bảng; trong bản xem trước nhấn nút sửa để hiện 3 nút dưới, thử từng chế độ chỉ di chuyển / chỉ đổi kích thước / chỉ xoá, rồi nhấn lại nút đó và nút sửa để ẩn 3 nút dưới.

## 2026-12-18 — Mức hiển thị Trợ năng cho bóng nổi, Giữ màn hình sáng, gộp Lối tắt nâng cao và widget không bị kéo giãn

### Yêu cầu
- Bóng nổi có 3 mức hiển thị: mức thường (trên ứng dụng khác), mức dùng Trợ năng (hiện cả trên màn hình khoá, thông báo, cài đặt) và mức tự động theo Trợ năng. Mức dùng Trợ năng tự về mức thường khi Trợ năng tắt.
- Thêm tùy chọn giữ màn hình sáng hoạt động cả khi ROM giới hạn thời gian tắt màn hình tối đa.
- Nút chọn màu hiển thị ô màu hiện tại ngay cạnh.
- Năm lối tắt nâng cao trong danh sách hành động gộp thành một mục "Lối tắt nâng cao"; nhấn vào mục này mới mở danh sách lựa chọn tiếp theo.
- Widget trên launcher bên thứ ba không bị kéo giãn méo khi ô launcher rộng hoặc cao hơn kích thước thiết kế.
- Hoàn lại cách bọc `FrameLayout` ép kích thước chung (làm hỏng widget trên launcher thứ ba, đặc biệt widget Nhạc bị cắt cụt và Âm lượng ngang bị dồn); giữ cách render cũ ổn trên launcher gốc và chỉ sửa riêng từng widget.

### Thay đổi trong mã
- `AssistiveCore.kt`:
  - `AppPrefs`: thêm `float_ball_display_mode` (`normal`, `accessibility`, `auto`) với `floatBallDisplayMode`, `setFloatBallDisplayMode`, `floatBallUsesAccessibilityOverlay`, `syncFloatBallDisplayMode`; đọc tương thích cờ cũ `float_ball_accessibility_mode`.
  - `hasOverlayPermission`: kiểm tra quyền hiển thị trên ứng dụng khác kèm `AppOpsManager` dự phòng cho ROM báo sai.
  - `KeepScreenOn`: khóa đánh thức (`WakeLock`) giữ màn hình sáng; khi có quyền `Settings.System.canWrite` thì tạm nâng thời gian tắt màn hình và lưu giá trị cũ (`keep_screen_on_timeout`) để trả lại khi tắt; tự áp dụng lại trong `PanelsApp.onCreate`. `toggleKeepScreenOn` dùng khóa này nên hoạt động không cần quyền ghi cài đặt hệ thống.
  - `ActionDispatcher`: thêm hằng `ADVANCED_SHORTCUTS` và tập `ADVANCED_ACTION_IDS`; thay 5 mục lối tắt nâng cao trong danh sách chọn bằng một mục nhóm; thêm `advancedChoices()`, `advancedLabel()`, `pickAdvancedShortcut()` để mở bước chọn thứ hai. Các mã hành động nâng cao cụ thể vẫn giữ nguyên để đọc/ghi và thực thi.
  - Thêm `KEEP_SCREEN_ON` vào danh sách hành động chọn được trong trình chọn hành động (`ActionChoice(KEEP_SCREEN_ON, ...)`).
- `FloatBallService.kt`: bóng nổi và thanh ẩn khi chạm cạnh dùng `WindowManager` của `AccessibilityService` với kiểu `TYPE_ACCESSIBILITY_OVERLAY` khi mức Trợ năng đang bật; các bảng/dialog vẫn dùng `TYPE_APPLICATION_OVERLAY`. Thêm `refreshOverlayLevel()` để dựng lại bóng khi đổi mức; thay các chỗ kiểm tra quyền bằng `AppPrefs.hasOverlayPermission`.
- `AdvancedSettingsActivity.kt`: thêm thẻ "Mức hiển thị bóng nổi" với 3 lựa chọn; tự đồng bộ lại mức khi quay lại màn hình và hiện thông báo/xin quyền khi thiếu quyền.
- `GlassUi.kt`: `paletteRow` thêm ô xem trước màu hiện tại (gồm độ mờ) cạnh nút chọn màu.
- `GestureSettingsActivity.kt`, `WidgetPickerActivity.kt`: mục "Lối tắt nâng cao" mở bước chọn thứ hai và lưu mã lối tắt cụ thể; nếu hành động đang chọn là một lối tắt nâng cao thì danh sách vẫn hiện đúng nhóm và nhãn của lối tắt đó.
- `AdvancedShortcutsActivity.kt`: danh sách lối tắt lấy từ `AdvancedShortcuts.entries` (gồm cả Trợ năng).
- `ActionGlyphView.kt`, `QuickSettingsTiles.kt`: thêm biểu tượng và nhãn cho nhóm lối tắt nâng cao.
- `GlassWidgets.kt`: bỏ `slotSizeDp`, `sizedOptions`, `cardSizeDp` và đoạn ép kích thước `widget_card` trong `render()`; `render()` trở lại đúng cách cũ (`layoutId` + `bindBackground` + `bind` theo kích thước ô launcher). Widget Nhạc 2x2 thu gọn ảnh bìa 44dp, nút nhỏ hơn và ẩn dòng nghệ sĩ khi ô thấp hơn 125dp thay vì cắt cụt; các cỡ khác giữ nguyên.
- Widget Âm lượng/Độ sáng: biểu tượng, nút +/- và % tự co giãn theo kích thước ô (tỉ lệ theo diện tích, giới hạn 0.75–2 lần); ảnh trong layout dùng `wrap_content` + `adjustViewBounds` để đổi cỡ thật khi kéo to/nhỏ.
- `widget_music.xml`: thu gọn khoảng cách để vừa ô 2x2. `widget_volume_horizontal.xml`, `widget_brightness_horizontal.xml`: căn lại cụm icon/giá trị ở giữa (icon 14dp, chữ 13sp, chừa lề 32dp hai bên) và nút -/+ 16dp cách mép 14dp để không dồn hoặc chồng nhau. `widget_volume_vertical.xml`, `widget_brightness_vertical.xml`: cụm giữa chừa lề trên/dưới 28dp, nút +/- 16dp cách mép 12dp.
- `glass_widget_volume_*.xml`, `glass_widget_brightness_*.xml`: đổi `resizeMode` thành `horizontal|vertical` để thanh dọc/ngang kéo được cả hai chiều (ví dụ 2x2) và thanh dọc dài ra theo chiều cao ô. Các layout thanh dùng `match_parent` nên tự giãn theo ô, không có rule ép khung/maxHeight dùng chung.
- `MainActivity.kt`, `BootReceiver.kt`, `SettingsScreen.kt`, `Themes.kt`, `AndroidManifest.xml`: dùng `hasOverlayPermission`, đồng bộ mức hiển thị, thêm quyền `WAKE_LOCK`, gọi `KeepScreenOn.apply` khi khởi động ứng dụng.
- `values/strings.xml`, `values-vi/strings.xml`: thêm chữ cho mức hiển thị, giữ màn hình sáng, lối tắt nâng cao và mô tả của chúng.

### Tệp thay đổi
- `PROJECT_MASTER_NOTE.md`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/manh/panelsassistive/ActionGlyphView.kt`
- `app/src/main/java/com/manh/panelsassistive/AdvancedSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/AdvancedShortcutsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/java/com/manh/panelsassistive/BootReceiver.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/GestureSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/GlassUi.kt`
- `app/src/main/java/com/manh/panelsassistive/GlassWidgets.kt`
- `app/src/main/java/com/manh/panelsassistive/MainActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/QuickSettingsTiles.kt`
- `app/src/main/java/com/manh/panelsassistive/SettingsScreen.kt`
- `app/src/main/java/com/manh/panelsassistive/Themes.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetPickerActivity.kt`
- `app/src/main/res/drawable/ic_shortcut_expansion.xml`, `ic_shortcut_panel.xml`, `ic_shortcut_radial.xml`, `ic_shortcut_toggle_ball.xml`, `ic_shortcut_volume.xml`
- `app/src/main/res/layout/widget_brightness_horizontal.xml`, `widget_brightness_vertical.xml`, `widget_music.xml`, `widget_volume_horizontal.xml`, `widget_volume_vertical.xml`
- `app/src/main/res/xml/glass_widget_brightness_horizontal.xml`, `glass_widget_brightness_vertical.xml`, `glass_widget_volume_horizontal.xml`, `glass_widget_volume_vertical.xml`
- `app/src/main/res/values/strings.xml`, `app/src/main/res/values-vi/strings.xml`

### Kiểm chứng
- Chỉ soát mã tĩnh và soát diff; parse XML các layout/provider hợp lệ. Máy không có JDK/Android SDK nên chưa biên dịch APK; chạy GitHub Actions "Android build" sau khi đưa file lên để xác nhận.
- Trên máy: thử 3 mức hiển thị bóng nổi (kể cả tắt Trợ năng khi ở mức 2 và 3); kiểm tra bóng nổi hiện trên màn hình khoá ở mức Trợ năng; bật/tắt giữ màn hình sáng từ lối tắt và kiểm tra màn hình không tắt sau thời gian chờ; xem ô màu hiện tại trong bảng chọn màu; mở danh sách hành động và xác nhận chỉ còn một mục "Lối tắt nâng cao" mở ra danh sách con; đặt widget lên launcher bên thứ ba ở ô rộng/cao khác nhau và kiểm tra: widget Nhạc ở ô thấp hiện dải ngang đầy đủ (không cắt ảnh bìa), Âm lượng ngang và Độ sáng dọc không dồn/chồng chữ, thanh dọc kéo dài theo chiều cao (1x2 lên 1x4), thanh ngang/dọc kéo được cả hai chiều (2x2).
- Lưu ý: các thay đổi trên chưa được nâng phiên bản (vẫn `versionCode 30`, `versionName "0.3.0"`).

## 2026-12-17 — v0.3.0: chạm ngoài bảng theo từng bảng, bóng nổi, menu vòng cung và danh sách ảnh/GIF

### Yêu cầu
- Tách riêng cách xử lý khi chạm ngoài cho từng loại bảng (bảng tiện ích, bảng mở rộng, menu vòng cung) và bật/tắt riêng cho mỗi bảng.
- Ba chế độ chạm ngoài: thao tác ngay (mặc định), đóng bảng trước, hoặc chỉ đóng bằng nút O/X trên bóng nổi.
- Đổi màu/viền/mờ của bóng nổi không được làm mất ảnh/GIF người dùng đã chọn; danh sách ảnh/GIF không bị tự xoá khi thêm ảnh mới.
- Menu vòng cung không bị co cụm khi bóng nổi ở sát mép trên/dưới; nhấn giữ mở cửa sổ nổi thống nhất giữa menu vòng cung và bảng mở rộng.
- Nút chọn màu mở rộng vùng bấm ra cả dòng.
- Ẩn công tắc cửa sổ tự do cho lối tắt vì ROM thực tế không hỗ trợ.
- Nâng phiên bản ứng dụng lên 0.3.0 (versionCode 30).

### Thay đổi trong mã
- `FloatBallService.kt`:
  - Thay đổi màu/viền/mờ của bóng nổi chỉ gọi `updateAppearance`; chỉ nạp lại URI ảnh/GIF khi nguồn ảnh thực sự đổi, nên giữ nguyên ảnh thay thế khi bật mờ khu vực nút.
  - Mỗi loại bảng lấy chế độ chạm ngoài và công tắc bật riêng. Ở chế độ “Đóng bảng trước”, bỏ `FLAG_NOT_FOCUSABLE` để cửa sổ bảng thực sự chặn sự kiện bên ngoài; “Thao tác ngay” giữ nguyên cờ touch-modal ban đầu của từng bảng.
  - Khi tạo cửa sổ mờ làm `WindowManager` tháo/gắn lại View bóng nổi, `onDetachedFromWindow()` không recycle bitmap ngay; bitmap chỉ được giải phóng khi service bỏ View thật sự và GIF/slideshow được khởi động lại khi gắn lại.
  - `computeRadialLayout`: tính `radiusScale` theo toàn bộ chiều cao khả dụng của màn hình nên khi kéo bóng nổi sát đáy hoặc sát đỉnh, các nút menu vòng cung không còn bị thu/co cụm vào tâm. Tăng phạm vi di chuyển (lề trên/dưới/cạnh còn `8dp`, lề cửa sổ `4dp`) và tự xoay/dịch cung nút vào khoảng trống phía trên/dưới khi bóng tiến sát mép màn hình.
  - Đồng bộ nhấn giữ mở cửa sổ nổi giữa menu vòng cung và bảng mở rộng qua `launchLongPressPanelItem`: hỗ trợ app thêm từ tab Ứng dụng (kể cả tuỳ chọn tạm dừng trợ năng trước khi mở app), truyền `launchTriggerPoint()`, mở cửa sổ nổi trước khi đóng menu sau 180ms, báo thông báo tương ứng khi tắt Cửa sổ tự do hoặc khi nhấn giữ mục Lối tắt. Bỏ `OPEN_SELECTED_SHORTCUT` khỏi `opensOverlay` để khôi phục bóng nổi đúng sau khi chạm lối tắt.
- `FloatBallSettingsActivity.kt`: đổi ảnh, GIF, đặt lại ảnh và cắt ảnh gửi hành động làm mới icon riêng; `addColorPickerRow` mở rộng vùng chạm ra cả dòng thay vì chỉ ô màu nhỏ.
- `AdvancedSettingsActivity.kt`: mục “Khi chạm ngoài bảng” mở trang cài riêng; mỗi bảng có công tắc và ba chế độ: thao tác ngay (mặc định), đóng bảng trước, hoặc đóng bằng nút O/X.
- `AssistiveCore.kt`: lưu chế độ theo từng bảng tiện ích, bảng mở rộng và menu vòng cung (`outside_panel_action`, `outside_panel_*`, `outside_*_action`); công tắc từng bảng mặc định bật.
- `AssistiveCore.kt`, `FloatBallSettingsActivity.kt`, `MainActivity.kt`: `FloatBallIconFiles` bỏ `prune()` tự xoá ảnh/GIF cũ ngay khi nhập file mới; thêm `isAvailable` để lọc bỏ các URI nội bộ đã mất file từ lỗi cũ, và chỉ `pruneUnused` khi danh sách `floatBallStaticUris` / `floatBallGifUris` thực sự thay đổi (xoá/đặt lại). `FloatBallIconImport.apply` và màn hình cài đặt bóng nổi luôn thêm mới (`append = true`) cho cả tab Ảnh và tab GIF, đặt icon vừa thêm lên đầu để dùng ngay trong khi giữ nguyên toàn bộ icon cũ cho tới khi người dùng bấm xoá. `ActionDispatcher` thêm `trigger` và `forceFreeform` cho luồng mở app đã chọn từ menu vòng cung.
- `GlassUi.kt`, `FloatBallSettingsActivity.kt`, `ThemeSettingsActivity.kt`: `GlassUi.paletteRow` và `paletteButton` đưa nút chọn màu ra chính giữa dòng, dùng nền trường kính (`fieldBackground`) và mở rộng vùng bấm ra toàn bộ 1 dòng; lưu trạng thái màu/độ mờ hiện tại cho các lần mở tiếp theo.
- `FreeformSettingsActivity.kt`, `GestureSettingsActivity.kt`, `AdvancedSettingsActivity.kt`, `FloatingApps.kt`: Android `LauncherApps.startShortcut` / trampoline lối tắt không hỗ trợ mở cửa sổ tự do trên ROM thực tế nên ẩn các công tắc cửa sổ tự do áp dụng riêng cho lối tắt (`openShortcut` / `openPanelShortcut` trả về `false`), đồng thời cập nhật mô tả phạm vi áp dụng (bảng tiện ích, bảng mở rộng, menu vòng cung và app thao tác).
- `app/build.gradle.kts`: `versionCode = 30`, `versionName = "0.3.0"`.

### Tệp thay đổi
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/MainActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/AdvancedSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/GlassUi.kt`
- `app/src/main/java/com/manh/panelsassistive/ThemeSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/FreeformSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/GestureSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatingApps.kt`
- `app/build.gradle.kts`

### Kiểm chứng
- Soát tĩnh: cân bằng ngoặc `{}`/`()`, kiểm tra toàn bộ caller của `ActionDispatcher.dispatch` và `FloatingApps`, parse toàn bộ file XML hợp lệ; máy không có JDK/Android SDK nên cần chạy GitHub Actions “Android build”.
- Trên máy: bật mờ khu vực nút và kiểm tra ảnh thay thế còn nguyên; thử ba chế độ chạm ngoài trên cả ba loại bảng (bảng tiện ích, bảng mở rộng, menu vòng cung); kéo bóng nổi sát mép trên/dưới xem menu vòng cung không còn co cụm; nhấn giữ một mục trong menu vòng cung và bảng mở rộng để mở cửa sổ nổi; thêm nhiều ảnh/GIF mới và xác nhận ảnh cũ vẫn còn trong danh sách; chạm cả dòng để mở bảng chọn màu; kiểm tra không còn công tắc cửa sổ tự do riêng cho lối tắt.

## 2026-12-17 — Kéo thả đổi thứ tự biểu tượng và bảng Trình chiếu ảnh

### Yêu cầu
- Chỗ chọn biểu tượng ảnh/GIF: bỏ nút "Di chuyển" (mở bảng ↑/↓), thay bằng nhấn giữ rồi kéo để đổi thứ tự giống danh sách menu vòng cung.
- Mục trình chiếu ảnh: bên ngoài chỉ còn nút "Trình chiếu ảnh"; nhấn vào mới mở bảng trình chiếu.
- Trong bảng trình chiếu: công tắc bật/tắt ở trên cùng; thời gian chuyển ảnh thay thanh trượt bằng hai ô nhập `[phút]` và `[giây]` (ví dụ 0 phút 0.5 giây); chọn ảnh đang có bằng công tắc từng ảnh hoặc thêm ảnh mới từ thư viện.
- Tốc độ chuyển ảnh từ 0.1 giây đến tối đa 60 phút.

### Thay đổi trong mã
- `FloatBallSettingsActivity.kt`:
  - `renderIconGrid`: mỗi ô biểu tượng ở chế độ sửa (bút chì) có nhãn kéo ở góc trên trái, nhấn giữ để bắt đầu kéo và thả lên ô khác để đổi thứ tự (`startIconItemDrag`, `onDragListener` giống `GestureSettingsActivity` của menu vòng cung). Bỏ `showIconMoveControls` (nút ↑/↓).
  - Khi bật chế độ sửa có dòng gợi ý "Nhấn giữ biểu tượng rồi kéo đến vị trí mới."
  - Bỏ việc tự tắt trình chiếu khi chọn hoặc thêm ảnh mới (trước đây chọn ảnh không ở đầu danh sách hoặc thêm ảnh là trình chiếu bị tắt).
  - Thay `slideshowControls()` bằng `showSlideshowDialog()`: bảng kính gồm công tắc bật/tắt, hai ô nhập phút/giây, danh sách ảnh hiện có với công tắc chọn từng ảnh, nút "Thêm ảnh từ thư viện", công tắc tạm dừng khi tắt màn hình và nút "Đóng".
  - Thời gian hợp lệ 100 ms đến 3.600.000 ms; nhập số lẻ bằng dấu chấm hoặc phẩy; khi rời ô hoặc đóng bảng sẽ chuẩn hoá lại giá trị trong khoảng cho phép.
  - Ảnh thêm từ thư viện trong bảng trình chiếu được nhập vào kho ứng dụng, thêm vào danh sách biểu tượng ảnh và tự chọn vào trình chiếu; quay lại bảng trình chiếu sau khi chọn ảnh.
  - Các công tắc/thời gian của trình chiếu và GIF gọi `refreshFloatBallIcon()` để bóng nổi tải lại nguồn ảnh ngay (trước đây gọi `updateFloatBall()` chỉ định vị lại bóng, không áp dụng thay đổi phát/dừng).
  - Khi xoá ảnh, danh sách ảnh trình chiếu được lọc theo danh sách còn lại.
- `AssistiveCore.kt`:
  - Lưu thời gian chuyển ảnh theo mili giây (`float_ball_slideshow_interval_ms`), đọc tương thích giá trị giây cũ (`float_ball_slideshow_interval`); hằng số `FLOAT_BALL_SLIDESHOW_MIN_MS = 100`, `FLOAT_BALL_SLIDESHOW_MAX_MS = 3_600_000`.
  - Thêm `floatBallSlideshowUris` / `setFloatBallSlideshowUris` (`float_ball_slideshow_uris`): danh sách ảnh người dùng chọn cho trình chiếu; chưa cấu hình thì dùng toàn bộ ảnh tĩnh như trước.
  - `clearFloatBallIcon` xoá thêm danh sách ảnh trình chiếu; `FloatBallIconImport` không tắt trình chiếu khi thêm ảnh.
- `FloatBallService.kt`:
  - Bộ đếm chuyển ảnh dùng `AppPrefs.floatBallSlideshowIntervalMs(context)`.
  - Khi trình chiếu bật, bóng nổi dùng danh sách ảnh đã chọn (`floatBallSlideshowUris`), rỗng thì quay về toàn bộ ảnh tĩnh.
- `values/strings.xml`, `values-vi/strings.xml`: thêm chữ cho bảng trình chiếu, gợi ý kéo thả và nhãn điều khiển kéo.

### Kiểm chứng
- Chỉ soát mã tĩnh: kiểm tra tên `R.string` có trong cả hai file ngôn ngữ, cân bằng ngoặc, parse XML hợp lệ, soát diff.
- Máy làm việc không có JDK/Android SDK nên chưa biên dịch APK. Chạy GitHub Actions "Android build" sau khi đẩy file lên để xác nhận biên dịch.
- Kiểm tra trên máy: mở Bóng nổi > Biểu tượng > nút ảnh > bút chì, nhấn giữ một ảnh rồi kéo lên ảnh khác; mở "Trình chiếu ảnh", bật công tắc, nhập 0 phút 0.5 giây, nhập 60 phút, thử số ngoài khoảng; tắt/bật từng ảnh; thêm ảnh từ thư viện rồi xem bóng nổi chạy đúng ảnh và đúng thời gian; xoá ảnh đang nằm trong trình chiếu.

### Upload note
- Chỉ đưa các file nguồn đã theo dõi trong repo lên GitHub. Không đưa thư mục `build`, `.gradle`, `local.properties`, thư mục lưu trữ `D:\panels_assistive_archive` hay các script/credential `ghcfg` vào repo.
- File đã sửa trong đợt này:
  - `app/src/main/java/com/manh/panelsassistive/FloatBallSettingsActivity.kt`
  - `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
  - `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
  - `app/src/main/res/values/strings.xml`
  - `app/src/main/res/values-vi/strings.xml`
  - `PROJECT_MASTER_NOTE.md`

## 2026-12-15 — Float Ball local blur and fill opacity

### Changes
- Replaced Float Ball `FLAG_BLUR_BEHIND` blur with a separate, non-touchable dialog window matching the Float Ball's size and position. It uses `Window.setBackgroundBlurRadius`, matching the radial menu's individual action-button blur, and does not request full-screen blur.
- The blur window now mirrors the Float Ball's `FLAG_LAYOUT_NO_LIMITS` state so it follows the bubble correctly when idle peek slides it partly beyond a screen edge.
- Added a 1–80 dp Float Ball blur intensity slider using the existing shared blur radius, matching radial action buttons without creating another preference.
- Added a 0–100% opacity slider stored in the alpha channel of the existing Float Ball background color preference.
- Reduced the built-in O artwork to 64% of the ball's width/height and made the X glyph smaller and thinner. User-selected images retain their original scale.

### Verification
- Source diff and resource-name checks completed. Android build and device rendering/touch behavior have not been verified for this change.
- Verify on Android 12+: blur remains inside the circular/squircle Float Ball area while dragging and never covers the full screen; test blur disabled, several blur strengths, fill opacity 0/100%, and O/X size.

## 2026-12-15 — Default launcher shortcuts and Float Ball appearance

### Completed in this revision
- Added Android launcher long-press shortcuts for Media Volume, Utility Panel, Expansion Panel, and Radial Menu. The Media Volume shortcut opens the system media-volume control.
- Added Float Ball appearance options for background color, border visibility/thickness, and blur within the Float Ball button area. Full-screen blur is not used for the Float Ball.
- Added a simple black app icon with a white ring and a transparent white-ring default Float Ball image.
- The Float Ball displays a close glyph while a panel/menu is open. A user-selected image remains the chosen image, including its own transparency.
- Initialize the Float Ball close glyph from the current overlay state when creating the view, so recreating the view while an overlay is open keeps the correct close affordance.

### Files changed
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallSettingsActivity.kt`
- `app/src/main/res/drawable-nodpi/panels_assistive_ball.png`
- `app/src/main/res/drawable-nodpi/panels_assistive_icon.png`
- `app/src/main/res/drawable/ic_shortcut_*.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-vi/strings.xml`
- `app/src/main/res/xml/shortcuts.xml`

### Build status
- GitHub Actions `Android build` for commit `d183c3a` completed successfully on 2026-12-15.
- `D:\panels_assistive_archive\last_build_log.txt` records an earlier failed run for a previous revision. It is superseded by the successful build for `d183c3a`.
- Device behavior still needs on-device confirmation, especially launcher shortcut availability, Float Ball blur, border thickness, and close-glyph transitions.

### Upload note
- The project source root is the repository itself. Upload/commit the tracked project files; do not include the separate archive helper scripts or credential files from `D:\panels_assistive_archive\ghcfg`.

## Completed in this revision
- Added a dedicated 1:1 Floating Bubble image/GIF crop editor.
- Crop editor supports drag position, zoom, and corner rounding.
- Static multi-image selections share the saved crop transform so slideshow does not create duplicate re-encoded files.
- GIFs are NOT re-encoded: source URI + crop metadata are stored, preserving animation and reducing storage/CPU work.
- Float Ball renderer applies the crop transform to both static images and animated GIF frames.
- Moved “Hiện nhãn cạnh biểu tượng ghi âm” into the “Ghi âm nhanh” section because it controls recording UI.
- Preserved the existing battery-saving GIF/slideshow defaults and lifecycle behavior.

## Files changed
- app/src/main/java/com/manh/panelsassistive/FloatBallIconCropActivity.kt
- app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt
- app/src/main/java/com/manh/panelsassistive/MainActivity.kt
- app/src/main/java/com/manh/panelsassistive/SettingsScreen.kt
- app/src/main/java/com/manh/panelsassistive/FloatBallService.kt
- app/src/main/AndroidManifest.xml
- app/src/main/res/values/strings.xml
- app/src/main/res/values-vi/strings.xml
- app/build.gradle.kts

## Build/test status
- Source ZIP structure preserved from v0.2.7 except for the new crop editor and metadata changes.
- Local Gradle build was not verified in this environment because the Gradle distribution download is unavailable offline.
- GitHub Actions should be used as the authoritative build check.

## Important behavior
- Animation remains OFF by default.
- GIF OFF = first-frame static display with no animation runner.
- GIF crop uses metadata rather than generating a new animated GIF.
- Screen-off and lifecycle shutdown still stop animation/timers.

## Next
- Add per-image crop editing for each image in a multi-image slideshow if desired.
- Continue Widget Engine: Music, Volume, Brightness and shared widget theme/color system.


## Build correction (2026-11-20)
- Fixed missing helper methods referenced by popup editing controls in `FloatBallService.kt`:
  - service-level `dp(Int)` conversion;
  - `roundedBackground(color, radiusDp)`;
  - `usesLandscapeLayout()` using the saved landscape-layout preference and current orientation;
  - `showOverlayDialog(AlertDialog.Builder)` for overlay dialogs;
  - `openWidgetPicker(type, position)` with the picker activity extras.
- Added the missing `android.net.Uri` import in `MainActivity.kt`.
- These changes address the reported unresolved references (`dp`, `roundedBackground`, `usesLandscapeLayout`, `showOverlayDialog`, `openWidgetPicker`, and `Uri`) and the cascading `FrameLayout.LayoutParams` type-inference errors.
- Build status: attempted `./gradlew :app:compileDebugKotlin --no-daemon`; Gradle 8.9 could not be downloaded because this environment has no DNS/network access to `services.gradle.org`. Therefore compilation remains unverified here. Run GitHub Actions to confirm.


## 2026-11-20 — v28.2 repair of missing FloatBallService panel methods and default visual mode

### Changes
- Restored the missing outer-service panel/Popup implementation methods in `FloatBallService.kt` from the earlier intact project source: `createPanelShortcut`, `launchPanelItem`, `scheduleCloseAfterTap`, `panelSwipeListener`, `changePanel`, `popupIconButton`, `popupActionButton`, `roundedControlBackground`, `frostedPanelBackground`, `selectedCellWidth`, `showOverlayPanel`, `applyPopupBlur`, `removePopup`, `keepFloatBallAvailable`, `bringFloatBallToFront`, `removeFloatBall`, `scheduleIdleDim`, and `overlayWindowType`. This restores real Popup lifecycle, gestures, panel navigation, shortcut rendering, and overlay presentation rather than adding placeholder methods.
- Kept the v28 image/GIF crop and battery-saving implementation intact.
- Changed `AppPrefs.popupBlurEnabled()` default from `true` to `false`. The default is now the static translucent/fake-glass panel without system background blur.
- When optional blur is enabled, existing settings for blur scope and radius/intensity remain available; dependent controls are hidden when blur is disabled.
- Reduced no-blur background dimming to 18%. Android versions below 12 continue using the static background because cross-window blur is guarded by the SDK check.

### Files changed
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`

### Build and test status
- Source restoration completed; ZIP integrity checked.
- Local Gradle build remains **not verified**: Gradle 8.9 wrapper download failed because this environment cannot resolve `services.gradle.org` (`UnknownHostException`); no system Gradle executable is installed.
- GitHub Actions must run `:app:compileDebugKotlin` / `assembleDebug` to confirm compilation.

### Next steps
1. Upload/overwrite the repository with this complete ZIP.
2. Run GitHub Actions and inspect the Kotlin compile stage.
3. On device, verify Popup open/close, swipe between panels, shortcut/app launch, idle dim, and static no-blur appearance.
4. Enable optional blur on a supported Android 12+ device and verify blur controls appear and blur can be disabled again.

## 2026-11-20 — v28.3 follow-up Kotlin compile repair

### Reported GitHub Actions errors addressed
- Added the missing screen-position helpers in `FloatBallService.kt`: `maxX`, `safeTop`, `maxY`, `clampPosition`, `persistPosition`, and `applyEdgeHide`.
- Corrected `selectedCellWidth()` to return the selected page's `cellWidthDp` (with a safe 64dp fallback), rather than returning a nullable `WidgetPanelPage`.
- Completed `overlayWindowType()` with the pre-Android-O `TYPE_PHONE` fallback, fixing the incomplete `if` expression.
- Confirmed that `panelSwipeListener`, `createPanelShortcut`, `removePopup`, and `scheduleIdleDim` are present as actual service members in this source. The previous diagnostics were consistent with parser/type errors around the incomplete helpers and malformed expressions, not missing stubs for these methods.

### Behavior notes
- Float Ball position is normalized and persisted against the usable screen area; status-bar height is accounted for vertically.
- Optional edge hiding moves most of the Float Ball beyond the nearest horizontal edge while leaving a small visible grip.
- Drag clamping keeps the Float Ball within the usable screen area before optional edge hiding is applied.

### Build/test status
- ZIP integrity is checked after packaging.
- Compilation is still not confirmed in this environment unless the Gradle wrapper can run with a locally available Gradle distribution. GitHub Actions remains the authoritative compile check.


## v28.4 Kotlin compile-error repair — 2026-11-20

### GitHub Actions errors addressed
- `FloatBallIconCropActivity.kt`: replaced the nonexistent `AppPrefs.floatBallCropCorner(...)` call with the existing `AppPrefs.floatBallCrop(...).corner` value.
- `FloatBallService.kt`: restored the missing Expansion Panel UI using the four persisted `AppPrefs.expansionShortcuts` slots. Empty slots open `WidgetPickerActivity` with `EXTRA_EXPANSION_SLOT`; assigned actions, apps, and shortcuts dispatch through `ActionDispatcher`; long-press clears an assigned slot.
- `FloatBallService.kt`: restored the missing brightness slider dialog. It reads/writes `Settings.System.SCREEN_BRIGHTNESS`; if WRITE_SETTINGS permission is absent, it presents the existing localized permission explanation and opens Android's per-app write-settings screen.
- `FloatBallService.kt`: fixed flashlight dispatch to call `FloatBallService.toggleFlashlight(context)` with its required context.
- `FloatBallService.kt`: replaced unresolved `refreshTile()` calls with the existing `QuickSettingsTiles.updateListeningServices(context)` helper.

### Files changed
- `app/src/main/java/com/manh/panelsassistive/FloatBallIconCropActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `PROJECT_MASTER_NOTE.md`

### Verification status
- Source-level checks: confirmed the crop preference API, expansion shortcut data model, WidgetPicker extras, ActionDispatcher encoding/dispatch, brightness permission strings, and QuickSettingsTiles helper exist in this project.
- ZIP integrity: to be checked after packaging.
- Gradle build: **not verified**. `./gradlew --no-daemon assembleDebug` was attempted, but Gradle 8.9 could not be downloaded because this environment cannot resolve `services.gradle.org` (`UnknownHostException`). GitHub Actions must run the actual compile.

### Next steps
1. Upload all files from the v28.4 source ZIP over the current repository.
2. Run GitHub Actions `assembleDebug`.
3. If compilation succeeds, test expansion shortcut add/launch/clear, brightness permission flow and brightness adjustment, flashlight action, and crop-corner persistence on a device.


## 2026-11-20 — v28.5 restore/redesign of brightness and expansion controls

### User reference and design direction
- Reviewed the supplied `Panels-Assistive-v26-thin-border-source.zip` and the supplied `80283.mp4`.
- The video shows a compact rounded volume-widget capsule with a central level indicator and +/- controls. The requested adaptation is a true draggable slider instead of +/- buttons, with an icon instead of the word label.
- The previous v28.4 brightness popup and expansion panel had drifted from the earlier control design. They are replaced with a consistent icon-first slider treatment.

### Changes
- `showBrightnessSlider()` now opens a compact horizontal pill: brightness icon, real SeekBar, and numeric percentage. No +/- buttons and no text label.
- `showExpansionPanel()` now uses the same rounded pill style for brightness, media, ringtone, notification, and alarm levels.
- Each slider row uses its matching icon, an actual SeekBar, and a percentage readout; labels are omitted from the visual UI.
- Existing system volume streams are updated through `AudioManager.setStreamVolume`.
- Brightness updates retain the Android `WRITE_SETTINGS` permission flow and manual brightness-mode handling.
- Existing expansion shortcut slots are retained as icon-only tiles; tap an empty tile to add a shortcut and long-press an occupied tile to remove it.
- Default panels use a static translucent gradient/background and do not require Android cross-window blur support. The existing optional blur preference remains responsible for applying blur when enabled.
- The crop editor, image/GIF metadata, battery-saving behavior, and other v28.4 project files are preserved.

### Files changed
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `PROJECT_MASTER_NOTE.md`

### Build and test status
- ZIP structure and CRC integrity checked after packaging.
- Attempted `./gradlew --offline --no-daemon assembleDebug`; wrapper still attempted to download Gradle 8.9 and failed with `UnknownHostException: services.gradle.org`.
- Therefore, **no successful local compilation is claimed**. GitHub Actions remains the authoritative compile/build check.

### Device verification checklist
1. Open Brightness Slider and verify the icon + slider + percentage capsule.
2. Drag the slider and verify brightness changes after granting WRITE_SETTINGS.
3. Open Expansion Panel and verify five icon-only slider rows update their corresponding system levels.
4. Verify the shortcut tiles can launch, add, and remove shortcuts.
5. Test with blur disabled on a device without cross-window blur support; the panel should still open using the static background.


## 2026-11-20 — v28.7 incremental interaction repair (based on v28.5)

### Changes completed
- Volume sliders now debounce system volume writes by 500 ms. Each drag update replaces the pending write for that stream; the final value is applied only after movement has paused for half a second. This applies while the overlay service is running, regardless of whether the Panels Assistive settings activity is foregrounded.
- Pending volume callbacks are cancelled and cleared when the service is destroyed.
- Edge-hide positioning now places 50% of the Float Ball outside the left/right display edge, leaving half of the bubble visible as the touch target.

### Files changed
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `PROJECT_MASTER_NOTE.md`

### Not yet implemented in this incremental revision
- One-second post-release Float Ball reveal followed by a gradual return animation.
- Center snap-point behavior and the dedicated Left / Center / Right position subpage.
- Shared “Nền bảng” settings with per-property utility-panel overrides.
- Correct view-local `BackgroundBlurDrawable` implementation for panel-only blur; current panel-only path still uses the window blur API and must be replaced.
- Full settings hierarchy/subpage reorganization and layout spacing pass.
- Independent brightness configuration page and the final vertical slider/panel layout refinements.

### Verification
- Source edits are limited to the volume update scheduling and edge-hide offset; ZIP integrity will be checked after packaging.
- Gradle compilation is **not verified** in this environment. Previous attempts could not download Gradle 8.9 because `services.gradle.org` was unreachable. Run GitHub Actions `assembleDebug` before installing.

### Next implementation order
1. Implement shared background preference model and utility-panel per-field overrides with migration-safe defaults.
2. Replace panel-only blur with an API 31+ view-background blur drawable, retaining a safe static-background fallback.
3. Add Float Ball reveal/return animation and center snap behavior.
4. Reorganize settings into dedicated subpages and finish spacing/slider layout refinements.


## 2026-11-20 — v28.8 follow-up: expansion layout and shared panel background entry

### User-reported issues addressed in source
- Added an explicit collapsible “Âm lượng / Media” section in the Expansion Panel. Its four volume streams can be hidden/shown independently of the brightness row.
- Wrapped the Expansion Panel content in a ScrollView and increased its available height cap so the shortcut row is reachable rather than being clipped by a fixed 390dp dialog height on shorter screens.
- Added a dedicated “Nền bảng” entry to the main Settings screen and a separate BackgroundSettingsActivity.
- Added shared preferences for panel base color, opacity, and corner radius; the Expansion Panel now reads these shared values. Blur enabled/scope/radius use the existing popup preferences and are editable from the new page.

### Files changed
- app/src/main/java/com/manh/panelsassistive/FloatBallService.kt
- app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt
- app/src/main/java/com/manh/panelsassistive/SettingsScreen.kt
- app/src/main/java/com/manh/panelsassistive/BackgroundSettingsActivity.kt (new)
- app/src/main/AndroidManifest.xml
- app/src/main/res/values/strings.xml

### Known incomplete items / verification
- The utility-panel per-field inheritance/override model is not implemented yet.
- The panel-only blur path still uses Window.setBackgroundBlurRadius and has not yet been replaced with a view-attached BackgroundBlurDrawable; do not claim panel-only blur is fixed.
- The shared color/opacity/corner values are currently applied to the Expansion Panel; other popup surfaces still need migration to the shared defaults.
- The collapse control currently collapses the four volume streams; the shortcut row remains visible.
- Static source review and ZIP integrity checks are required. Gradle compilation/device testing are not verified in this environment.


## v28.9 – Slider redesign and Kotlin compile fix (2026-11-20)

### Updated
- Replaced the platform `SeekBar` in the Expansion Panel and compact brightness popup with one custom-drawn slider component (`SliderTrackView`). The new control uses a consistent rounded track, blue active segment, centered white thumb, and direct touch-to-value mapping.
- Removed the percentage text from slider rows to keep the control uncluttered. Brightness still calls `updateBrightness`; audio rows still use the existing `scheduleStreamVolume` debounce callback.
- Reworked slider row surfaces to a subtler translucent rounded style.
- Fixed the reported Kotlin error around `ScrollView.LayoutParams` by using `ViewGroup.LayoutParams` when adding the panel to the ScrollView.

### Validation
- Source-level edits applied to `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`.
- ZIP integrity will be checked before delivery. Android/Gradle compilation and on-device visual/touch testing have **not** been verified in this environment.

### Remaining checks
- Run the GitHub Actions Android build and share any new compiler output if it fails.
- Test thumb positioning, drag responsiveness, volume update timing, brightness permission flow, and shortcut visibility on-device.
- Confirm whether the redesigned slider appearance matches the requested reference; further visual tuning may be needed after a device screenshot.

## v28.10 — Modern action glyphs, shortcut-only collapse, standalone vertical brightness

### Changes
- Replaced the Expansion Panel's collapsible “Âm lượng / Media” header. All four volume rows (media, ring, notification, alarm) now remain visible; there is no media-collapse control.
- Added a centered minimal chevron toggle that collapses/expands only the shortcut tile row. The chevron direction changes with the state.
- Removed the brightness row from the Expansion Panel. The dedicated Brightness Slider action now opens its own narrow vertical control with only a brightness icon and a draggable vertical track; it does not include volume controls or shortcuts.
- Refined the action glyph drawing style toward consistent, thin, rounded, minimal line icons. Updated flashlight, Home, and Recents glyph geometry and reduced stroke weight across the action glyph set and popup icons.
- Kept existing brightness permission handling and system brightness writes, plus existing volume stream debounce behavior.

### Files changed
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/ActionGlyphView.kt`

### Verification
- Source checks: confirmed the Expansion Panel no longer contains a brightness row or a media-collapse header; shortcut visibility is controlled by the centered chevron; the standalone brightness action uses a dedicated vertical slider view.
- ZIP integrity: checked after packaging.
- Gradle compilation is **not verified**. `./gradlew --offline --no-daemon :app:compileDebugKotlin` still attempted to download Gradle 8.9 and failed because `services.gradle.org` could not be resolved (`UnknownHostException`). Run GitHub Actions to verify Kotlin compilation and APK packaging.

### Device checks
1. Open Expansion Panel: confirm all volume rows stay visible.
2. Tap the centered chevron: confirm only shortcut tiles hide/show.
3. Open the Brightness Slider action: confirm it opens a separate vertical brightness-only control and dragging changes system brightness (after granting WRITE_SETTINGS if requested).
4. Review action icon appearance and report any specific glyphs that still look outdated.

## 2026-11-20 — v28.11 XGesture icon library and panel restoration

### User-requested changes
- Replace the legacy hand-drawn action glyphs with the Lucide outline icon library used in XGesture 1.66.0's icon library.
- Restore brightness control in the Expansion Panel.
- Fix the standalone vertical brightness panel so the top brightness icon is not clipped.
- Make Expansion Panel and standalone brightness panel use the shared “Nền bảng” preferences.

### Changes in this source
- Added `LucideGlyphView.kt`, a small runtime renderer that resolves icon names through `lucide_icons.tsv` and draws glyphs using the Lucide font.
- Added the Lucide font resource and icon-name/codepoint catalog from XGesture's packaged icon library. The font/catalog are attributed in `THIRD_PARTY_NOTICES.md` under the ISC license; no XGesture application implementation files were copied.
- Replaced `ActionGlyphView` hand-drawn paths with Lucide outline glyphs.
- Replaced the local popup control glyph renderer with Lucide glyphs, including chevrons for shortcut collapse/expand.
- Rebuilt the Expansion Panel's level-control section in the XGesture five-column vertical-slider arrangement: brightness, media, ringtone, notifications, and alarm. Each column has a Lucide icon, a vertical draggable track, and a compact label.
- Added `sharedPanelBackground()` and applied the shared background color, opacity, corner radius, and border to both the Expansion Panel and standalone brightness panel. Existing popup blur preferences continue to be applied by the shared overlay-window path.
- Increased the standalone brightness panel's available height and adjusted its top padding/icon size so the brightness icon and slider fit without clipping.

### Files changed
- `app/src/main/java/com/manh/panelsassistive/ActionGlyphView.kt`
- `app/src/main/java/com/manh/panelsassistive/LucideGlyphView.kt` (new)
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/res/font/lucide.ttf` (new)
- `app/src/main/assets/lucide_icons.tsv` (new)
- `THIRD_PARTY_NOTICES.md`

### Verification and remaining work
- Verified every icon name referenced by `ActionGlyphView` and the popup icon mapping exists in the bundled Lucide catalog.
- Source ZIP integrity is checked after packaging.
- Gradle compilation and on-device visual/interaction tests are not verified in this environment. Run GitHub Actions `assembleDebug` and test both panels on-device.
- The Expansion Panel now uses the five-column vertical slider layout based on XGesture's `ExpandPanelSlidersSection` structure. This is a UI reimplementation in the existing Android View project, not a direct copy of XGesture's Compose application code.

## 2026-11-20 — v28.12 Unified panel appearance and working flashlight toggle

### User-requested changes
- The “Nền bảng” page and the widget panel (“Bảng tiện ích”) appearance settings diverged; synchronize them.
- The flashlight quick action did not turn the torch on.

### Changes in this source
- Made `AppPrefs.sharedPanelColor/Opacity/Corner` the single source of truth for every overlay panel: the widget popup now uses `sharedPanelBackground()` exactly like the Expansion Panel and standalone brightness panel (previously the popup used per-page color/opacity with a different corner radius).
- Moved the appearance controls to one place. `BackgroundSettingsActivity` (“Nền bảng”) owns the palette (`AppPrefs.panelPalette`), a custom HSV color picker, opacity, corner radius, and blur (scope + intensity), with a live preview that mirrors the service styling (1 dp stroke `argb(65,225,238,250)`).
- Removed the duplicated blur switch/scope/intensity, opacity slider, and color palette from `WidgetPanelSettingsActivity`; its card now shows a note plus a “Cài đặt Nền bảng” button, and its preview renders with the shared color/opacity/corner.
- Added `OverlaySurface` tracking (widgets/expansion/brightness) in `FloatBallService` so `ACTION_UPDATE_POPUP_APPEARANCE` rebuilds the currently open surface and re-applies its window background immediately.
- Flashlight: `ACTION_TOGGLE_FLASHLIGHT` previously re-sent its own intent (infinite loop, torch never toggled). It now calls `performFlashlightToggle()`, which uses `CameraManager.setTorchMode` on the back camera with a flash unit, persists state in `AppPrefs.flashlightEnabled`, and observes real torch state via a `CameraManager.TorchCallback` registered in `onCreate` / unregistered in `onDestroy`. When the CAMERA permission is missing it opens `MainActivity` with `EXTRA_REQUEST_CAMERA_PERMISSION` + `EXTRA_RUN_TORCH_AFTER_PERMISSION`, and the existing permission flow toggles the torch after the grant.

### Files changed
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/BackgroundSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetPanelSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-vi/strings.xml`

### Verification and remaining work
- Gradle compilation and on-device tests are not verified in this environment. Run GitHub Actions `assembleDebug`, then on-device: change color/opacity/corner/blur in “Nền bảng” and confirm the widget popup, Expansion Panel, and brightness panel all update; invoke the flashlight action (first time should prompt for camera permission) and confirm the torch turns on and off.

## 2026-11-20 — v28.13 XGesture-style faux-glass settings UI

### User-requested changes
- Make the interface more professional, modelled on XGesture (the project follows XGesture).
- Stability first: the default visual is faux glass; blur remains an optional enhancement.

### Changes in this source
- Added `GlassUi.kt`, a shared design kit adapted from XGesture's capsule design tokens: navy page gradient `#091422 → #0D1E30 → #07101D`, blue accent `#7CBEFF`, 16/18 dp page padding, 16 dp card padding, 14 dp pill buttons, 1 dp light rim, icon tiles with bundled Lucide glyphs.
- Faux glass is implemented with static `LayerDrawable`s (1 dp `argb(36,255,255,255)` stroke + vertical gradient `argb(32→13)` fill). No runtime blur is used by default; the existing blur switch in "Nền bảng" stays as an optional enhancement applied by `FloatBallService`.
- Restyled all settings screens with the kit: main settings (`SettingsScreen.kt`), widget panel editor (`WidgetPanelSettingsActivity.kt`), "Nền bảng" (`BackgroundSettingsActivity.kt`), widget picker (`WidgetPickerActivity.kt`), float icon crop editor (`FloatBallIconCropActivity.kt`).
- Edge-hide/orientation selectors in settings are now segmented pill tabs; selected tab text uses the accent color. Sliders use the accent track/thumb; switches use white thumb on a blue tinted track.
- `MainActivity` and activity system bars use the shared `PAGE_COLOR`; `colors.xml` updated to the new palette.
- Blur controls in "Nền bảng" are grouped in the blur card and only visible while the optional blur switch is on; the live preview mirrors `sharedPanelBackground()` styling.

### Files changed
- `app/src/main/java/com/manh/panelsassistive/GlassUi.kt` (new)
- `app/src/main/java/com/manh/panelsassistive/SettingsScreen.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetPanelSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/BackgroundSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetPickerActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallIconCropActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/MainActivity.kt`
- `app/src/main/res/values/colors.xml`

### Verification and remaining work
- Static review only; Gradle compilation and on-device visual tests are not possible in this environment. Run GitHub Actions `assembleDebug` and check the main settings, "Bảng tiện ích", "Nền bảng", widget picker, and crop screens; verify blur remains optional and panels are unaffected in their default faux-glass state.

## 2026-11-20 — v28.14 Compact settings menu, per-panel background, edge hide v2, effects screen

### User-requested changes
- The widget popup background is edited only inside "Bảng tiện ích"; brightness slider and expansion panel keep the shared "Nền bảng".
- Main settings became a compact menu: Float Ball (with an inline quick on/off switch), Widget panels, Quick recording, Actions & gestures, Effects, Advanced settings.
- Edge hide reworked: per-orientation switches (portrait/landscape) with a centre-notched -100..100 slider (0 = no hide), plus auto side switching so whichever side is dragged is the side hidden.
- Effects screen: blur toggle + blur area + intensity, haptics toggle + strength, tab transition style (none/fade/slide/flip), entry to shared panel background.

### Changes in this source
- `AppPrefs`: added popup panel color/opacity/corner (defaults follow the shared values), `tabTransition`, and per-orientation edge-hide flags/values; `FloatBallService` uses `popupPanelBackground()` for the widget popup while expansion/brightness use `sharedPanelBackground()`. Edge hide is applied on show, drag end, and reposition with auto-mirror side detection. `changePanel()` animates the widget list using the selected tab transition.
- New screens: `FloatBallSettingsActivity` (icon, size, opacity, corner, boot start, snap, idle dim, edge hide), `GestureSettingsActivity` (all gesture actions + assistant replacement), `RecordingSettingsActivity` (input sources, control labels, mic permission), `EffectsSettingsActivity` (blur, haptics, transitions, background entry), `AdvancedSettingsActivity` (permissions, battery, QS tiles, backup, status). `SettingsScreen` is now a short menu with Lucide icons, quick switches, and chevrons; the landscape-layout toggle moved into the widget panel editor.

### Files changed
- `app/src/main/java/com/manh/panelsassistive/SettingsScreen.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallSettingsActivity.kt` (new)
- `app/src/main/java/com/manh/panelsassistive/GestureSettingsActivity.kt` (new)
- `app/src/main/java/com/manh/panelsassistive/RecordingSettingsActivity.kt` (new)
- `app/src/main/java/com/manh/panelsassistive/EffectsSettingsActivity.kt` (new)
- `app/src/main/java/com/manh/panelsassistive/AdvancedSettingsActivity.kt` (new)
- `app/src/main/java/com/manh/panelsassistive/WidgetPanelSettingsActivity.kt`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/res/values/strings.xml`

### Verification and remaining work
- Static review only; no local JDK/Android SDK, so Gradle compilation must run through GitHub Actions. On-device checks: menu navigation, quick switches, edge-hide slider per orientation with auto side switching, widget popup background independence, and each tab transition style.

## 2026-11-20 — v28.15 In-panel blur fix, popup blur split, 8 expansion shortcuts, brightness bar, popup/preview inset

### User-requested changes
- "Mờ trong phạm vi nền bảng" did nothing: panel-scope blur now opts the window into the blur pipeline and actually blurs behind the panel (XGesture style).
- The widget panel gets its own blur toggle + intensity inside "Bảng tiện ích → Nền bảng tiện ích", independent from the Effects screen.
- Expansion panel shortcuts grew from 4 to 8 slots, laid out as two rows of four.
- Standalone brightness slider is taller, sits in a wider panel, and has larger top/bottom insets so the icon and thumb never crowd each other.
- The live widget popup and the in-settings preview now share the same layout: top-aligned grid, 2dp grid inset, no vertical re-centering, so row 0 sits close to the panel's top edge in both.

### Changes in this source
- `FloatBallService.applyPopupBlur(window, surface)`: `FLAG_BLUR_BEHIND` is added whenever blur is active (it was missing for panel scope, which is why only full-screen blur worked); background radius is used for panel scope, behind radius for screen scope; widget popup reads the new widget blur prefs and is always panel-scoped. Blur is re-applied after `dialog.show()`/`setLayout`, after background drawable swaps, and on cross-window blur changes.
- `AppPrefs`: added `widgetPanelBlurEnabled`/`widgetPanelBlurRadius`; `EXPANSION_SHORTCUT_SLOTS = 8` with padded reads for saved lists and widened write bounds.
- `WidgetPanelSettingsActivity`: new "Làm mờ nền bảng" block in the background card (toggle + 0..80 slider, SDK 31+ only), and the preview container now mirrors `showPopup()` exactly (top-aligned surface, 2dp grid padding, horizontal centering only).
- `FloatBallService.showBrightnessSlider()`: panel 92x374dp, 24dp top/bottom padding, 26dp icon with 16dp clearance, 44x250dp track.
- Effects screen copy clarifies that its blur applies to the expansion panel and brightness slider, while the widget panel has a separate setting.

### Files changed
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetPanelSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/res/values/strings.xml`

### Verification and remaining work
- Static review only; no local JDK/Android SDK, so Gradle compilation must run through GitHub Actions. On-device checks: panel-scope blur on Android 12+, independent widget blur, 8 expansion shortcuts (picker + long-press remove), brightness bar spacing, and matching top inset between preview and live popup.

## 2026-11-20 — v28.16 Widget updates only while panels are visible, fade-in opening

### User-requested changes
- Widgets no longer keep receiving/applying updates in the background while the float ball service idles; the widget host listens only while the widget panel is open (and pauses while the screen is off).
- The widget panel now fades in (~200 ms, slight scale for self-drawn panels) so RemoteViews inflation does not read as a janky instant appearance.
- The widget panel preview in settings only keeps its host alive while the editor screen is in front (loads on entering/resuming, stops on pause).

### Changes in this source
- `FloatBallService`: `widgetHost.startListening()` moved out of `onCreate` into `startWidgetUpdates()`, paired with `stopWidgetUpdates()` in `removePopup()`, `onDestroy()`, and screen-off; screen-on re-arms the host and rebuilds the grid. `showPopup()` starts the host, shows the window first, then inflates widgets via `root.post { populateWidgetList(root) }` during the fade. `showOverlayPanel()` fades/scales content in when `ValueAnimator.areAnimatorsEnabled()` allows it.
- `WidgetPanelSettingsActivity`: preview host lifecycle tied to `onResume`/`onPause`/`onDestroy` through `startPreviewHost()`/`stopPreviewHost()`, with a guard flag.

### Verification and remaining work
- Static review only; run the GitHub Actions build and check: open/close widget panel (no background widget updates after close, fade-in without a hard pop), screen off/on with the panel open, and settings preview while leaving/returning to the editor.

## 2026-11-20 — v28.17 Recording UI redesign, QS quick-action tile, settings search, widget blur scope

### User-requested changes
- Quick recording got a new, consistent identity: recording settings, playback dialog, saved-recordings library and the floating recording controls now all follow the expansion panel / brightness slider glass language, with Lucide icons instead of platform drawables.
- The quick-recording row in Settings uses `audio-lines`, and action shortcuts reuse the settings-screen icons (`audio-lines` for recording, `square-stack` for the widget panel, `settings-2` for app settings, ...).
- The widget panel editor now offers both blur scopes: "Làm mờ toàn bộ màn hình" and "Chỉ làm mờ trong phạm vi bảng".
- The live widget panel's top gap was still thicker than the preview; dialog decor system-bar insets are now consumed so content starts at the panel edge, and the preview/live chains stay identical.
- "Thao tác và cử chỉ" moved directly under "Bóng nổi", and Settings gained a search field in the top-right corner (diacritic-insensitive filtering of every row).
- New "Cài đặt nhanh" card inside "Thao tác và cử chỉ": pick action 1 (its icon becomes the QS tile icon, tap runs it) and action 2 (long-press on the tile runs it through the QS tile preferences activity), plus a one-tap "Thêm ô vào cài đặt nhanh" request.

### Changes in this source
- `AppPrefs`: `widgetPanelBlurScope`, `quickTilePrimaryAction` (default widget popup) and `quickTileSecondaryAction` (default flashlight).
- `FloatBallService`: `applyPopupBlur` reads the widget scope for `OverlaySurface.WIDGETS`; `showOverlayPanel` disables decor-fit system windows and consumes window insets (with the pre-R layout flags) so overlay content is never pushed down by status/navigation bar padding.
- `WidgetPanelSettingsActivity`: scope chips (glass tab style) inside the widget blur block.
- `QuickSettingsTiles.kt`: `QuickActionTileService` renders the action glyph into the tile icon, runs action 1 on click and refreshes its label/state; `QuickTileActionsActivity` (Theme.NoDisplay, `QS_TILE_PREFERENCES`) runs action 2 on long-press; `requestAddQuickAction` requests the tile via `StatusBarManager`.
- `WidgetPickerActivity`: new picker targets for the two quick-tile actions.
- `RecordingSettingsActivity`: glass header cards with icon tiles, selectable source rows (at least one source stays on), labels toggle, gesture shortcut / saved-recordings shortcuts, permission card.
- `RecordingPlaybackActivity`: full glass redesign — rounded gradient panel, Lucide play/pause/rewind/folder controls, glass seek card, library rows with icon tiles, and custom glass dialogs replacing `AlertDialog`/`PopupMenu` for share/delete.
- `BackgroundRecordingService`: floating controls use Lucide pause/play/square glyphs, a grip drag handle, glass colors and secondary labels.
- `SettingsScreen`: search field in the header row, row filtering, empty-state text, and the new menu order.
- `AndroidManifest.xml`: registers `QuickActionTileService` and `QuickTileActionsActivity`.

### Files changed
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetPanelSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/SettingsScreen.kt`
- `app/src/main/java/com/manh/panelsassistive/GestureSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetPickerActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/QuickSettingsTiles.kt`
- `app/src/main/java/com/manh/panelsassistive/ActionGlyphView.kt`
- `app/src/main/java/com/manh/panelsassistive/RecordingSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/RecordingPlaybackActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/BackgroundRecordingService.kt`
- `app/src/main/AndroidManifest.xml`

### Verification and remaining work
- Static review only; no local JDK/Android SDK, so Gradle compilation must run through GitHub Actions. On-device checks: widget blur scope both ways on Android 12+, live-vs-preview top gap, settings search with/without Vietnamese diacritics, quick-action tile add/tap/long-press (ROM dependent), recording overlay, playback dialog and library, and share/delete glass dialogs.

## 2026-11-20 — v28.18 Theme + widget sections, panel-scope blur actually working, thinner live top rim

### User-requested changes
- New "Giao diện" section with 5 palettes (Aurora, San hô, Bạc hà, Tím mây, Hổ phách) that recolours the whole app: accents, page gradients, status/navigation bars, floating panels and every home-screen widget.
- New "Widget" section listing only the widgets from the reference mockup: Pin, Âm lượng (horizontal + vertical), Đồng hồ, Nhạc. Widgets are `AppWidgetProvider`s, so third-party launchers can host them; each card offers "Thêm …" via `requestPinAppWidget` when supported.
- Widget and Giao diện rows sit directly below Hiệu ứng in the main settings list.
- Live widget panel still had a thick top rim versus the preview, and "Chỉ làm mờ trong phạm vi bảng" had no visible effect; find open-source references to consult.

### Changes in this source
- `styles.xml`: new `GlassOverlayDialog` (`windowIsTranslucent`, `windowFloating`, transparent window background, no dim/min-width) used by every overlay panel dialog.
- `FloatBallService`:
  - `showOverlayPanel()` creates the dialog with `GlassOverlayDialog`, sets `PixelFormat.TRANSLUCENT`, assigns the glass drawable as the *window* background, zeroes decor padding before and after `show()`, consumes window insets (`WindowInsets.CONSUMED` on R+), and uses `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`.
  - `applyPopupBlur()` now sets `setBackgroundBlurRadius` only when a real blur is available and the scope is panel-only; lowers the glass background alpha to 168 while panel-scope blur is on (blur draws under the window surface, so a ~80 % opaque glass hid it) and restores 255 when off.
  - `ACTION_UPDATE_POPUP_APPEARANCE` for the widget panel refreshes the window background, re-zeroes decor padding and re-applies blur after theme changes.
  - Expansion panel and brightness slider moved their glass to `windowBackground` instead of the content view, so they follow the same chamfered, un-padded path.
- `Themes.kt` (`AppTheme`, `AppThemes.ALL/current/apply`, `PanelsApp`): palette application writes theme key + shared/popup panel colour/opacity/corner, refreshes GlassUi, the popup window and all widgets.
- `GlassUi`: palette is no longer constant — `applyTheme()` re-syncs accents and page colours from the active theme.
- `ThemeSettingsActivity`, `WidgetSettingsActivity`: glass settings screens (palette rows with preview + check, widget cards with pin action, cross-links).
- `GlassWidgets.kt` + `widget_*` layouts/provider XMLs + 4 receivers in `AndroidManifest.xml`: battery, volume (portrait/landscape), clock, music widgets with bitmap-drawn glass, theme accent glow and rim; `GlassWidgets.refreshAll()` on theme change.
- `SettingsScreen`: "Widget" (`layout-grid`) and "Giao diện" (`palette`) rows below "Hiệu ứng".

### Root causes behind the two bugs (references consulted)
- Blur never applied: AOSP `DecorView.updateBackgroundBlurRadius()` forces the radius to 0 unless `Window.isTranslucent()`; the service's default dialog theme was opaque. Fixed with the translucent dialog theme.
- Blur invisible even when enabled: the glass background alpha (~204/255) sat above the blurred content. AOSP's window-blur guide lowers the window background alpha while blur is on; we follow that (168 vs 255).
- Thick live top rim: `DecorView.setWindowBackground()` reads the drawable's `getPadding()` into decor padding, and prior inset handling left status-bar padding in place — both pushed content down. Zeroing decor padding and consuming insets removes it.

### Files changed
- `app/src/main/res/values/styles.xml`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/Themes.kt`
- `app/src/main/java/com/manh/panelsassistive/GlassUi.kt`
- `app/src/main/java/com/manh/panelsassistive/ThemeSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/GlassWidgets.kt`
- `app/src/main/java/com/manh/panelsassistive/SettingsScreen.kt`
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/AndroidManifest.xml`
- new widget layouts in `app/src/main/res/layout/widget_*.xml`, `app/src/main/res/xml/glass_widget_*.xml`

### Verification and remaining work
- Static review only; compile through GitHub Actions "Android build". On-device: Android 12+ with "Allow window-level blurs" enabled — panel-scope blur inside the panel bounds only, live vs preview top rim, brightness/expansion glass intact, theme switch recolouring widgets, widget pin on a third-party launcher.
- Known limit: a Dialog window cannot draw behind the status bar; if the rim still looks off with a translucent bar, the next step is switching the overlay from Dialog to a `WindowManager` view.

### Follow-up CI fix (v28.18)
- GitHub Actions đầu tiên báo `GlassWidgets.kt:124/125 Argument type mismatch: Long but Int expected` — hằng `0xE4000000` vượt `Int.MAX_VALUE` nên Kotlin suy ra `Long`. Đã thêm `.toInt()` cho cả hai biểu thức trong `cardBitmap()`; đã rà toàn bộ hằng hex 8 chữ số khác (đều đã có `.toInt()` hoặc nằm trong giới hạn Int).

## v28.19 — Glass widgets, expansion settings, free layout

### Widgets (home screen)
- `GlassWidgets.kt` rewritten around a bitmap-drawn white glass card (`cardBitmap`): vertical white gradient, white rim, optional stacked lightning watermark in blue-grey. Text on the card is now dark navy (`#182434` / `#3A4A60`) so it reads like the reference white card; theme accent only tints the volume +/− and music play buttons.
- Sizes: battery 2x2, clock 2x2, music 2x2, volume vertical 1x2, volume horizontal 2x1 (split into `GlassVolumeVerticalWidget` / `GlassVolumeHorizontalWidget` with separate provider XMLs and manifest receivers).
- Interaction: value/bg taps open the app (`MainActivity`); music card taps go through `WidgetLaunchActivity`, which resolves the package currently playing via `AudioManager.getActivePlaybackConfigurations()` and opens its launcher intent (fallback: `CATEGORY_APP_MUSIC`, then `MainActivity`). Prev/play/next dispatch media keys.
- `BatteryWidgetReceiver` (power connected/disconnected, battery low/okay) refreshes the battery card without polling; `updatePeriodMillis` stays at 30 min.

### Expansion panel
- New `ExpansionSettingsActivity` (Cài đặt → Bản mở rộng): reorder bars up/down, show/hide each bar (at least one stays), add/replace/remove shortcuts (8 slots, `WidgetPickerActivity` action picker).
- `showExpansionPanel()` now renders `AppPrefs.expansionSliders()` in order (default brightness, ring, notification, alarm, media — media last, far right), has no "+" cells, and hides the chevron/shortcut block when all slots are empty. Window width/height is computed from the bar count and shortcut rows, and stays centered.
- Audio bars call `applyStreamVolume` while dragging and `finishStreamVolume` on release.

### Volume outside the app
- `finishStreamVolume` verifies `getStreamVolume` after `setStreamVolume`; when an OEM ROM (OnePlus/Oppo/Realme) silently ignores the background-service call, it retries through `VolumeApplyActivity` (transparent, `Theme.Translucent.NoTitleBar`, `noHistory`), which is the accepted workaround for the background volume restriction.

### Panel editor
- Free layout switch (`AppPrefs.panelFreeMode`, default off) in `WidgetPanelSettingsActivity`; when on, live panel move/resize and preview move/resize skip overlap checks, and `addPanelItem(..., allowOverlap = true)` keeps the chosen cell.
- Auto-size when adding a widget into a panel: span = ceil(min size / cell size) clamped to 2..6 in both axes. If the remaining columns at the target cell are narrower than 2 (e.g. 1x3), a confirm dialog (`Tiếp tục` / `Thôi`) explains that the widget may display oddly; manual resize still allows values beyond 6x6 (e.g. 5x10).

### Cleanup
- Removed now-unused `createSliderPill`, `SliderTrackView`, `sliderPillBackground`, `scheduleStreamVolume`, `pendingVolumeUpdates`, `addVolumeSliderRow`.

### Verification
- Static review only. Gate: GitHub Actions "Android build". On device: pin each widget and check glass/watermark/text contrast, tap targets, music tap opening the playing app, expansion reorder/hide + shortcuts add/remove, free layout overlap in the live panel, auto-size confirm at a 1-column edge, and media volume change while Facebook is in front.

## v28.20 — Cửa sổ tự do + icon pack

### Cửa sổ tự do (`Cài đặt nâng cao`)
- `FloatingApps`: app mở từ bảng tiện ích / action "mở app" đi qua `FloatingApps.open()`. Khi bật, thử theo thứ tự: Shizuku (`am start-activity --windowingMode 5 <pkg>/<cls>`, cần quyền Shizuku) → `ActivityOptions.setLaunchWindowingMode(5)` + `setLaunchBounds` (reflection, không cần quyền) → mở bình thường.
- Shizuku chỉ được nhắc quyền khi người dùng mở màn Cài đặt nâng cao và bấm "Cấp quyền Shizuku"; nếu chưa cài, nút dẫn tới Play Store. `enableFreeformSupport()` bật `enable_freeform_support` + `development_force_resizable_activities` một lần khi bật công tắc.
- Thêm dependency `dev.rikka.shizuku:api/provider:13.0.0`, khai báo `rikka.shizuku.ShizukuProvider` với authority `${applicationId}.shizuku`.

### Icon pack (`Giao diện`)
- `IconPacks`: phát hiện gói icon ADW/Nova (6 theme actions), đọc `assets/appfilter.xml`, `assets/drawable.xml`, chuỗi `iconback/iconmask/iconupon` từ resources của gói mà không cần thư viện zip.
- Công tắc "Áp dụng icon pack" + chọn gói; công tắc "Mặt nạ & lớp phủ" ghép iconback + icon gốc (clip bằng iconmask) + iconupon cho app không có icon trong gói; bọc bọc fallback glass squircle khi gói thiếu iconback.
- `IconOverrideActivity`: 2 tab App / Lối tắt (lối tắt lấy từ các trang panel + expansion shortcuts), ô tìm kiếm, mỗi dòng mở tuỳ chọn "Chọn ảnh từ máy" (copy PNG vào `filesDir/icons`), "Chọn icon từ gói" (danh sách có tìm kiếm) hoặc "Đặt lại".
- Override lưu JSON trong prefs (`icon_overrides`), key `type|value`; icon panel (`FloatBallService.createPanelShortcut`), preview editor và danh sách chọn app đều đi qua `IconPacks.resolve()`.

### Verification
- Static review only. Gate: GitHub Actions "Android build". On device: bật cửa sổ tự do với/không có Shizuku trên ROM hỗ trợ freeform; cài 1 icon pack, bật/tắt mặt nạ; thay icon 1 app bằng ảnh và bằng icon gói rồi xem trong bảng tiện ích.

### Follow-up CI fix (v28.20)
- GitHub Actions báo manifest merger: `dev.rikka.shizuku:api:13.1.5` khai báo minSdk 24 > 23 của dự án. Đã hạ cả `api` và `provider` về **13.0.0** (minSdk 23, vẫn có `newProcess`, `checkSelfPermission`, `isPreV11`, listener Shizuku) thay vì nâng minSdk và mất hỗ trợ Android 6.

### Follow-up CI fix (v28.20 #2)
- `FloatBallService`: hai lời gọi `addVerticalLevelSlider` / `VerticalBrightnessTrackView` truyền trailing lambda nên rơi vào tham số `onFinished` (optional) thay vì `onChanged`/`onValueChanged`; đổi sang named argument.
- `IconPacks`: `android.content.res.Resources` không có `packageName`; truyền package của gói icon xuyên suốt `findFirst`/`resolveId`.
- `OverlayActivities`: `AudioPlaybackConfiguration.isActive()` và `getClientUid()` là API ẩn (không có trong SDK công khai); đọc bằng reflection trong try/catch, lỗi thì rơi về `CATEGORY_APP_MUSIC` như trước.

## v30 — Widget glass 2.0, mặt nạ icon, icon bóng nổi

### Mặt nạ icon pack
- `IconPacks.maskMode()` nhận diện hai quy ước ADW/Nova bằng alpha góc (1,1) so với tâm: góc đục + tâm trong = khung đen → `DST_OUT`, ngược lại = shape trắng → `DST_IN`. Trước đây luôn dùng `DST_IN` nên pack dạng khung đen bị khoét lỗ.
- `masked()`: chỉ vẽ `iconback` khi pack có, vẽ icon full-bleed rồi clip bằng mask, cuối cùng mới ghép `iconupon`. Bỏ lớp back giả tự tạo.

### Bảng tiện ích
- `FloatBallService.createPanelShortcut` và `WidgetPanelSettingsActivity.previewTile` không còn đặt background cho ô, mất viền trắng quanh app/shortcut.

### Widget
- Biên tập lại `GlassWidgets`: mặt kính bo `34dp`, watermark tia sét, màu chữ lấy từ `AppPrefs.widgetTextColor` (mặc định `0xFF182434`), fill trắng theo mức (pin dọc từ đáy, âm lượng ngang trái→phải mép mềm 14dp), `refreshSoon` bắn 2 update 70ms/180ms để thấy hoạt ảnh.
- Âm lượng: nhãn đổi thành icon loa, nút +/− tint accent, text % dùng màu chữ; widget dọc fill theo chiều cao.
- Nhạc: layout 1 hàng × 3 cột `[ −  ‹  phát/tạm dừng  ›  + ]`, không còn chữ; icon đổi play/pause theo `AudioManager.isMusicActive`; thêm `ic_wg_pause`, `ic_wg_volume`; xoá `ic_media_stop` không dùng.
- Pin: sửa fill + màu chữ + tap target.
- Mọi widget bấm vào thân mở app đã gán (`AppPrefs.widgetShortcut`) hoặc `MainActivity`; widget nhạc có thêm lựa chọn mở app đang phát (`WidgetLaunchActivity` + `EXTRA_OPEN_MEDIA`).
- Cài đặt widget: thẻ "Mở nhanh" (chọn/bỏ gán app, công tắc "Widget nhạc mở app đang phát") và thẻ "Màu chữ" (5 swatch + `PanelColorPicker` tuỳ chỉnh).

### Bóng nổi
- Icon mặc định trong `FloatBallIconView.onDraw` thay bằng gradient accent (`GlassUi.ACCENT` → `ACCENT_STRONG`) squircle theo `cornerPercent`, glyph vòng tròn đứt nét + chấm giữa màu trắng — cùng ngôn ngữ với icon trong Cài đặt.

### Verification
- Static review only. Gate: GitHub Actions "Android build". On device: icon pack dạng khung đen không còn khoét lỗ, bảng tiện ích hết viền, widget pin/nhạc/âm lượng hiển thị và bấm đúng, bóng nổi mặc định khớp màu accent.

### Follow-up (v30) — icon bảng tiện ích theo kích thước ô
- `createPanelShortcut` nhận `tileWidthDp`/`tileHeightDp`; icon = `min(tileW, tileH) - 18dp` (kẹp 18..320) nên ô 2x3 hiển thị icon cỡ 2x2, ô 1x1 icon cỡ 1x1.
- `createPopupItem`, grid của bảng nổi và `previewTile` trong trình biên tập truyền span đã kẹp theo số cột/hàng, nên icon phóng to/thu nhỏ đúng ô thực tế.
- Lối tắt ở bảng mở rộng giữ nguyên cỡ cũ (tile 52dp → icon 40dp).

## v30.1 — Công tắc viền trắng cho nền bảng

### Yêu cầu
- Thêm nút bật/tắt viền trắng trong bảng tiện ích và Nền bảng; khi gạt tắt, nền bảng mất hẳn đường viền sáng (trong suốt).

### Thay đổi trong mã
- `AppPrefs.panelBorderEnabled` / `setPanelBorderEnabled` (mặc định bật, khóa `panel_border_enabled`) là một công tắc dùng chung cho mọi bảng nổi.
- `FloatBallService.panelBackground()` chỉ gọi `setStroke(1dp, argb(65,225,238,250))` khi công tắc bật, nên bảng tiện ích, bảng mở rộng và thanh độ sáng cùng mất viền khi tắt.
- `BackgroundSettingsActivity` (“Nền bảng”) và `WidgetPanelSettingsActivity` (thẻ “Nền bảng tiện ích”) có hàng “Viền trắng” + `GlassUi.switch`; bật/tắt cập nhật ngay phần xem trước và gọi `refreshPopupAppearance` / `refreshPopupSurface` để vẽ lại bảng đang mở.
- Preview của cả hai màn hình cũng chỉ vẽ stroke khi công tắc bật.

### Tệp thay đổi
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/java/com/manh/panelsassistive/FloatBallService.kt`
- `app/src/main/java/com/manh/panelsassistive/BackgroundSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetPanelSettingsActivity.kt`

### Kiểm chứng
- Chỉ soát mã tĩnh; cổng build là GitHub Actions “Android build”. Trên máy: mở bảng tiện ích rồi tắt “Viền trắng” trong Nền bảng tiện ích — viền biến mất ngay; mở Nền bảng tắt cùng công tắc — bảng mở rộng/thanh sáng cũng mất viền; bật lại thì viền trở về như cũ.

## v31 — Widget nhạc kính mờ, tự co giãn và điều khiển MediaSession

### Yêu cầu
- Thẻ nhạc phong cách kính mờ: ảnh bìa bên trái, tên bài + nghệ sĩ, hàng nút chia đều; trạng thái chờ đẹp khi không phát nhạc.
- Chạm vào ảnh bìa/thông tin mở app đang phát; không có app phát thì mở app được gán cho widget.
- Play/Pause/Prev/Next điều khiển đúng MediaSession đang hoạt động.
- Gán app nhạc mặc định, gán riêng từng widget ghim, và nút “Phát nhạc ngay”.
- Widget phải đổi bố cục theo kích thước: 2×2 mặc định, 4×2 kéo dài, 4×4 phóng to; nút chia đều, không bị ẩn khi thu nhỏ.

### Thay đổi trong mã
- `WidgetMedia.kt` (mới): đọc `MediaSessionManager.getActiveSessions` (sau khi người dùng cấp truy cập thông báo) để lấy tên bài, nghệ sĩ, ảnh bìa và trạng thái phát; gửi lệnh qua `MediaController.TransportControls`, rơi về `AudioManager.dispatchMediaKeyEvent` khi không có session. `MediaNotificationListener` chỉ đánh thức khi thông báo media xuất hiện/đổi/biến mất (không polling) và gọi `GlassWidgets.refreshSoon` + refresh sau 900 ms. `activePackage()` ưu tiên session đang phát, sau đó `activePlaybackConfigurations` (reflection, API 26+).
- `GlassWidgets.kt`: `MusicSize` + `musicSize(options)` (COMPACT < 200dp rộng, WIDE ≥ 200dp, LARGE ≥ 220×200) chọn 3 layout; `bindMusicCard` dùng kính dày hơn (alpha 140/82, viền 150) có sheen phía trên; `roundedBitmap` cắt ảnh bìa bo góc, `artPlaceholderBitmap` vẽ ô kính + glyph Lucide “music” khi chưa có ảnh; `musicTapPending` / `musicPlayNowPending` mở `WidgetLaunchActivity`; `GlassWidgetProvider.onReceive` chuyển `EXTRA_WIDGET_ID` xuống `handleAction(context, action, widgetId)`; `GlassMusicWidget` đọc snapshot, đổi cỡ chữ/icon theo size, gắn PendingIntent prev/next/toggle (hoặc play-now khi chưa có session), và xoá gán riêng trong `onDeleted`.
- Layout mới: `widget_music.xml` (2×2, art 56dp + hàng nút 3 ô weight bằng nhau), `widget_music_wide.xml` (4×2, art 88dp bên trái, cột phải chứa text + hàng nút weight), `widget_music_large.xml` (4×4, art 132dp, hàng nút 58dp chia đều), `widget_art_bg.xml` (ô ảnh bìa bo 18dp). Provider `res/xml/glass_widget_music.xml`: min 110×110dp, resize cả hai chiều, target 2×2.
- `OverlayActivities.kt`: `WidgetLaunchActivity` nhận `EXTRA_MEDIA_TAP` (mở app đang phát → app gán riêng → app “Mở nhanh” → app nhạc hệ thống) và `EXTRA_PLAY_NOW` (resume session của app gán hoặc mở app rồi gửi KEYCODE_MEDIA_PLAY sau 1,5 s).
- `WidgetSettingsActivity.kt`: thẻ âm thanh mới — trạng thái truy cập thông báo + nút cấp quyền, chọn app nhạc mặc định, “Phát nhạc ngay”, và danh sách widget nhạc đang ghim để gán app riêng từng cái. Bỏ công tắc “Widget nhạc mở app đang phát” (logic mới tự ưu tiên app đang phát).
- `AssistiveCore.kt`: prefs `music_widget_package` (mặc định) và `music_widget_package_<id>` (riêng từng widget, fallback về mặc định rồi app “Mở nhanh”).
- Manifest: đăng ký `MediaNotificationListener` với `BIND_NOTIFICATION_LISTENER_SERVICE`; `<queries>` thêm `MediaBrowserService` và `MEDIA_BUTTON`; chuỗi `music_listener_label` (en/vi).

### Quyền / component
- `NotificationListenerService` chỉ để lấy quyền đọc `MediaSessionManager` (Android 5.1+ yêu cầu người dùng bật trong Cài đặt → Truy cập thông báo). Không có quyền này widget vẫn chạy: hiện “Đang phát nhạc/Chưa phát nhạc” theo `AudioManager.isMusicActive`, điều khiển bằng phím media.
- `AppWidgetProvider` (`GlassMusicWidget`) + `PendingIntent` broadcast cho nút, `PendingIntent.getActivity` cho vùng chạm (trampoline trong suốt vì Android 10+ chặn khởi chạy activity từ background).

### Tệp thay đổi
- `app/src/main/java/com/manh/panelsassistive/WidgetMedia.kt` (mới)
- `app/src/main/java/com/manh/panelsassistive/GlassWidgets.kt`
- `app/src/main/java/com/manh/panelsassistive/OverlayActivities.kt`
- `app/src/main/java/com/manh/panelsassistive/WidgetSettingsActivity.kt`
- `app/src/main/java/com/manh/panelsassistive/AssistiveCore.kt`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/res/layout/widget_music.xml`, `widget_music_wide.xml`, `widget_music_large.xml`
- `app/src/main/res/drawable/widget_art_bg.xml`
- `app/src/main/res/xml/glass_widget_music.xml`
- `app/src/main/res/values/strings.xml`, `values-vi/strings.xml`

### Kiểm chứng
- Chỉ soát mã tĩnh; cổng build là GitHub Actions “Android build”. Trên máy: ghim widget nhạc (2×2), kéo thành 4×2 và 4×4 để thấy art/nút phóng to và chia đều; cấp truy cập thông báo rồi mở YouTube Music/Nhaccuatui để thấy tên bài + ảnh bìa, thử pause/next/prev; tắt nhạc rồi chạm Play để kiểm tra “Phát nhạc ngay”; chạm vào thân widget khi đang phát để mở đúng app, khi im lặng để mở app đã gán.

### Follow-up CI fix (v31)
- GitHub Actions: `WidgetMedia.kt:281 Unresolved reference 'release'` — `android.media.session.MediaController` không có `release()` trong SDK công khai (chỉ `MediaBrowser` mới có `disconnect()`); đã bỏ hàm `release()` và mọi lời gọi `sessions.forEach { release(it) }` trong `snapshot`/`activePackage`/`send`/`resume`. Controller do framework quản lý, không cần giải phóng thủ công.

## v32 — Thiết kế kính tối, ảnh tròn căn giữa, widget độ sáng và cập nhật thời gian thực

### Yêu cầu
- Widget nhạc: ảnh bìa tròn hoàn toàn căn giữa trên cùng, tên bài + nghệ sĩ căn giữa, hàng Prev / Play / Next căn giữa dưới cùng; nền kính tối có độ loang; trạng thái chờ gọn.
- Hệ màu thống nhất: chữ và mọi icon màu trắng (mặc định), vệt accent chỉ dùng cho thanh mức và nút Play.
- Widget âm lượng ngang mỏng, bỏ %, chỉ còn icon (đổi theo mức); nửa trái = giảm, nửa phải = tăng; bỏ chạm mở app.
- Widget âm lượng dọc: nửa trên = tăng, nửa dưới = giảm; icon + ở sát mép trên, − sát mép dưới, luôn bám mép khi kéo dài; bỏ chạm mở app.
- Icon tăng/giảm của cả 4 widget mức nằm sát mép ngoài (trên/dưới hoặc trái/phải) và bám mép khi đổi kích thước.
- Cập nhật thời gian thực khi bấm nút âm lượng vật lý hoặc đổi độ sáng.
- Bỏ widget Pin (không hoạt động); thêm widget độ sáng dọc + ngang cùng hệ với âm lượng.
- Các widget khác (đồng hồ) theo ngôn ngữ thiết kế của thẻ nhạc; gán riêng từng widget nhạc có thêm lựa chọn “Không mở app”.

### Thay đổi trong mã
- `GlassWidgets.kt`:
  - `cardBitmap(...)` vẽ kính navy đậm (alpha 148/102, thẻ nhạc 176/124), sheen trắng phía trên, quầng accent `RadialGradient` góc dưới phải, halo trắng thêm cho thẻ nhạc, viền trắng 1dp alpha 92; `drawLevelFill` tô accent có vạch sáng 2dp ở biên mức.
  - `circularArtBitmap` cắt ảnh bìa thành hình tròn có vành sáng, hoặc đĩa kính + glyph “music” khi chờ; `glyphBitmap` render glyph Lucide trắng cho icon RemoteViews.
  - `GlassWidgetProvider` không còn watermark pin; `GlassLevelWidget` dùng chung cho âm lượng/độ sáng: một glyph ở giữa, hai vùng chạm chia đôi (`widget_up`/`widget_down`), icon +/− đặt ở mép (`widget_up_icon`/`widget_down_icon`) nên bám góc khi kéo dài; `GlassVolumeWidget` chỉnh `STREAM_MUSIC` với `FLAG_SHOW_UI`; `GlassBrightnessWidget` ghi `SCREEN_BRIGHTNESS` (bước 24, kẹp 1..255, chuyển chế độ MANUAL), khi thiếu `WRITE_SETTINGS` thì vùng chạm mở màn hình cấp quyền qua `WidgetLaunchActivity`.
  - `WidgetLevelObserver`: `ContentObserver` trên `volume_music` và `SCREEN_BRIGHTNESS` (không polling) → `refreshLevelWidgets()`; đăng ký từ `PanelsApp.onCreate`, `BootReceiver`, `onUpdate` và `bind` của widget mức.
  - Xoá `GlassBatteryWidget`, `BatteryWidgetReceiver`, `roundedBitmap`, `artPlaceholderBitmap`, watermark tia sét; thẻ nhạc dùng chữ trắng, nghệ sĩ `#D9FFFFFF`, nút Play tròn accent + icon trắng.
- `AssistiveCore.kt`: sentinel `AppPrefs.WIDGET_NO_APP`; `musicWidgetPackage(id)` trả rỗng khi widget được gán “không mở app”; thêm `musicWidgetNoApp(id)`.
- `OverlayActivities.kt`: `WidgetLaunchActivity` thêm `EXTRA_OPEN_WRITE_SETTINGS` (mở `ACTION_MANAGE_WRITE_SETTINGS` cho package); `openMusicApp` tôn trọng lựa chọn “Không mở app”.
- Layout/drawable/provider mới: `widget_brightness_vertical.xml`, `widget_brightness_horizontal.xml`, `glass_widget_brightness_vertical.xml`, `glass_widget_brightness_horizontal.xml`; viết lại `widget_volume_vertical.xml`, `widget_volume_horizontal.xml` (2 vùng chạm + icon mép), `widget_music*.xml` (ảnh tròn căn giữa/chữ trắng), `widget_clock.xml` (chữ trắng), `widget_card_bg.xml` (kính navy dự phòng); xoá `widget_battery.xml`, `glass_widget_battery.xml`; provider âm lượng đặt `updatePeriodMillis=1800000` để đăng ký lại observer sau khi process bị kill.
- `AndroidManifest.xml`: bỏ receiver Pin + `BatteryWidgetReceiver`; thêm receiver độ sáng dọc/ngang.
- `WidgetSettingsActivity.kt`: thay thẻ Pin bằng 2 thẻ độ sáng; cập nhật mô tả âm lượng (chia đôi, không %, không mở app) và nhạc (ảnh tròn căn giữa); hộp chọn app nhạc có thêm “Không mở app (chỉ hiển thị bài hát)” cho gán riêng từng widget; thẻ màu chữ đổi thành ghi chú hệ chữ trắng cố định.

### Kiểm chứng
- Chỉ soát mã tĩnh (máy không có JDK/Android SDK); cổng build là GitHub Actions “Android build”.
- Trên máy: bấm nút âm lượng vật lý và xem widget ngang/dọc cập nhật ngay; kéo dài widget để icon +/− bám mép; chạm nửa trái/phải và nửa trên/dưới; cấp quyền “Chỉnh sửa cài đặt hệ thống” cho widget độ sáng; ghim thẻ nhạc 2×2/4×2/4×4 để xem ảnh tròn căn giữa và hàng nút chia đều; chọn “Không mở app” cho một widget nhạc rồi chạm thân thẻ.

## v33 — Chuẩn kính mờ trong suốt nhẹ, loang theo ảnh bìa, chữ trắng có bóng

### Yêu cầu
- Nền widget chỉ đục khoảng 18–35% để thấy rõ hình nền; thêm gradient/ánh loang mềm (trắng hoặc màu nhẹ từ một góc); viền 0,75–1dp trắng alpha 25–35%; bo góc lớn.
- Toàn bộ chữ/icon dùng tông trắng; không còn tình trạng đen/trắng lẫn lộn; không để tiêu đề bị cắt cụt bằng “…”.
- Thẻ nhạc: ảnh bìa tròn căn giữa, tên bài + nghệ sĩ 1 dòng căn giữa, hàng Prev / Play / Next căn giữa; loang lấy tông nhẹ từ ảnh bìa; giữ nguyên mở app đang phát/app gán, điều khiển MediaSession, gán app riêng và “Play music now”.
- Widget âm lượng/độ sáng giữ thiết kế đồng bộ: ngang mỏng chia đôi trái/phải, dọc chia đôi trên/dưới, icon tăng/giảm bám mép ngoài, không hiện %, cập nhật thời gian thực.

### Thay đổi trong mã (vòng tinh chỉnh này)
- `GlassWidgets.cardBitmap`: hạ alpha nền navy còn 76→46 (≈30%→18%, thẻ nhạc 88→52 ≈35%→20%); sheen trắng 22/30; bloom RadialGradient góc dưới phải (music 64, thẻ mức 40); halo trắng 30; thêm scrim đen mờ 18% ở nửa dưới thẻ nhạc để chữ trắng rõ trên hình nền sáng; viền trắng 0,9dp alpha 76 (≈30%); bo góc 32dp.
- `GlassWidgets.artTint(art)`: lấy màu trung bình 12×12 từ ảnh bìa (ưu tiên pixel rực), pha 45% + 15% về trắng để làm quầng loang mềm. `bindMusicCard` nhận thêm `art` và được gọi từ `GlassMusicWidget.bind` (thay cho `bindBackground`).
- `glyphBitmap`: thêm `setShadowLayer` bóng đen mờ giúp icon trắng đọc được trên kính sáng; dùng glyph Lucide `skip-back/forward/play/pause` cho nút nhạc (bỏ `tintedBitmap` không còn dùng).
- Chữ nhạc: tự thu nhỏ cỡ chữ khi tiêu đề/nghệ sĩ dài (0,72/0,84 cho tiêu đề; 0,8/0,9 cho nghệ sĩ), `ellipsize="marquee"` + `singleLine` thay cho “…” ở cả 3 layout; thêm `shadow` cho text.
- `widget_clock.xml`: chữ trắng + bóng mềm; `widget_card_bg.xml`: placeholder kính sáng 35%→18%, viền 0,9dp alpha 30%.
- Copy trong `WidgetSettingsActivity` cập nhật theo chuẩn kính trong nhẹ.

### Kiểm chứng
- XML đã parse hợp lệ bằng PowerShell `[xml]`; Kotlin chỉ soát tĩnh (máy không có JDK/SDK) — chạy GitHub Actions để xác nhận biên dịch.
- Trên máy: đặt widget trên hình nền sáng/tối để kiểm tra độ xuyên thấu và độ rõ chữ; phát nhạc có ảnh bìa màu để xem quầng loang đổi theo bìa; thử tiêu đề dài để xác nhận chữ thu nhỏ, không có dấu “…”; kiểm tra icon +/− bám mép khi kéo dài widget.

## v34 — Widget nhạc thứ 2: ảnh bìa phủ kính mờ (provider độc lập)

### Yêu cầu
- Thêm một widget nhạc hoàn toàn tách biệt, không sửa/ghi đè widget nhạc cũ: ảnh bìa làm nền trong thẻ kính mờ, tên bài (1 dòng, trắng đậm, cắt “…”) và nghệ sĩ (1 dòng, trắng nhạt) ở trên, hàng Previous / nút tròn Play–Pause / Next ở dưới.
- Bo góc 22–26dp, viền mảnh 0,75–1dp có bắt sáng ở mép trên; lớp phủ đủ tương phản để chữ/icon không chìm vào ảnh bìa.
- Trạng thái chờ khi chưa có nhạc/chưa cấp quyền: kính mờ gọn, tiêu đề chờ + gợi ý chạm mở app nhạc, nút điều khiển mờ; không báo lỗi, không lẫn đen/trắng.
- Chạm thân thẻ/thông tin mở app đang phát hoặc app đã gán; các nút điều khiển MediaSession; dùng chung hệ thống gán app riêng và “Play music now”.
- Tách provider, file appwidget-provider, layout và drawable riêng; khai báo manifest.

### Thay đổi trong mã
- `GlassMusicCoverWidget.kt` (mới): provider thứ hai. `coverBitmap()` vẽ thẻ 24dp bo góc trên `Bitmap`: ảnh bìa thu nhỏ 1/14 rồi phóng lên (mờ mịn, center-crop), scrim navy 3 điểm dừng (52%/29%/69% ở đỉnh/giữa/đáy), sheen trắng 11%, bloom RadialGradient lấy tông từ bìa (fallback accent), vệt sáng trắng dọc mép trên, viền 0,9dp trắng alpha 88. Không có bìa → nền kính navy + glyph “music” mờ 15% làm watermark.
- `sideCircleBitmap()`: nút Previous/Next là đĩa 34dp (nền trắng 18%, viền 1dp trắng 30%) có glyph skip-back/forward, alpha 178 khi chờ và 245 khi phát; nút giữa dùng `circleBitmap` 46dp tô accent (alpha B3 chờ / E6 phát) + glyph play/pause trắng.
- `bind()`: lấy snapshot MediaSession với app gán của chính widget; tiêu đề “Chưa phát nhạc”/“Đang phát nhạc” và gợi ý “Chạm để mở ứng dụng nhạc”/“Chạm để mở <app>”/“Không mở ứng dụng”; cỡ chữ co theo kích thước (15,5–19sp tiêu đề, 12–14sp nghệ sĩ). Click: prev/next/toggle qua `GlassWidgets.pending`, Play khi chờ dùng `musicPlayNowPending`, chạm thân/thông tin dùng `musicTapPending`; `onDeleted` xoá gán riêng.
- `handleAction()`: gửi lệnh MediaSession với app gán, sau đó `refreshMusicSoon` + `refreshMusicWidgets` để cả hai thẻ nhạc đồng bộ.
- `GlassWidgets.kt`: thêm `GlassMusicCoverWidget` vào `providers`; thêm `musicProviders`, `refreshMusicWidgets()`, `refreshMusicSoon()`; mở `artTint()` để thẻ mới dùng chung.
- `WidgetMedia.kt`: mọi lần refresh nhạc (notification listener, playNow, resume) chuyển sang refresh cả hai provider.
- `BootReceiver.kt`: refresh cả hai widget nhạc sau khởi động.
- `WidgetSettingsActivity.kt`: thêm thẻ “Nhạc ảnh bìa (2×2)” để ghim; mục “Gán riêng từng widget” liệt kê widget của cả hai kiểu (“Widget nhạc N”, “Widget nhạc ảnh bìa N”).
- Tài nguyên mới: `res/layout/widget_music_cover.xml` (FrameLayout + ảnh nền, tiêu đề/nghệ sĩ căn giữa, spacer weight, hàng prev/play/next dùng weight + centerInside), `res/xml/glass_widget_music_cover.xml` (2×2, resize cả hai chiều, minResize 120×110dp, update 30 phút), `res/drawable/widget_music_cover_bg.xml`, `res/drawable/widget_music_cover_play_bg.xml`; manifest thêm receiver `.GlassMusicCoverWidget` nhãn “Nhạc ảnh bìa”.

### Kiểm chứng
- Toàn bộ XML parse hợp lệ; Kotlin chỉ soát tĩnh (không có JDK/SDK trên máy) — chạy GitHub Actions “Android build”.
- Trên máy: ghim cả hai widget nhạc rồi phát một bài có ảnh bìa màu — thẻ mới phải mờ nền theo bìa, chữ trắng rõ, nút giữa đổi play/pause; thử tiêu đề dài (cắt “…”, không tràn), trạng thái chưa phát (kính mờ + gợi ý), chạm thân thẻ mở đúng app, gán app riêng cho từng widget và “Phát nhạc ngay”; kiểm tra hai thẻ cùng cập nhật khi bấm prev/next.

## v35 — Mặc định mới + dựng lại cài đặt menu vòng cung

### Yêu cầu (đã làm)
- Bỏ công tắc bật/tắt bảng tiện ích: chỉ mở khi có hành động gọi.
- Cửa sổ tự do: mặc định chạm mở toàn màn hình, nhấn giữ mở cửa sổ nổi.
- Mức hiển thị bóng: mặc định “Tự động theo Trợ năng”, xếp lên đầu rồi đến “Chỉ hiển thị trên ứng dụng khác”; bỏ lựa chọn “Dùng Trợ năng”.
- Khoanh vùng tìm kiếm: mặc định tắt rung.
- Cử chỉ mặc định: chạm 1 = bảng mở rộng, chạm 2 = bảng tiện ích, chạm 3 = menu vòng cung, nhấn giữ = đèn pin.
- Gán hành động menu vòng cung không tự nhảy vào mục cài đặt.
- Cài đặt menu vòng cung: lưới 2 cột (trái 7 ô vòng ngoài, phải 5 ô giữa vòng trong), ô trống có dấu +, icon trên tên dưới (tên 2 dòng), nút giữ để kéo ở góc trái trên và nút x góc phải trên; vị trí nút trong menu cố định theo ô; tên hành động mặc định tắt; làm mờ mặc định tắt (bật mới hiện khu vực + mức mờ); gộp khoảng cách, kích thước (mặc định 40dp, tối đa 80dp) và độ bo góc (mặc định 100%) vào “Khu vực chỉnh bóng lối tắt”; nền nút thành công tắc bật/tắt màu nền (độ trong suốt mặc định 50%).
- Menu vòng cung chưa gán gì: không hiện nút nào, hiện hộp thoại báo chưa gán kèm nút + thêm nhanh (mục mới vào ô giữa vòng trong).

### Thay đổi trong mã
- `SettingsScreen.kt`: bỏ `checked`/`onChecked` của hàng “Bảng tiện ích”.
- `AssistiveCore.kt`: `widgetPopupEnabled` luôn true; `circleSearchVibrate` mặc định false; `freeformPolicy` mặc định 2 = FULLSCREEN_LONG_FREE_WINDOW; `floatBallDisplayMode` mặc định AUTO (giá trị “accessibility” cũ tự thành AUTO); thêm mô hình ô cố định `radialMenuSlots`/`setRadialMenuSlots`/`setRadialMenuSlot`/`moveRadialMenuSlot` (hoán đổi)/`addRadialMenuItem` (ưu tiên ô 9 giữa vòng trong) + di trú từ danh sách cũ; `radialMenuCornerPercent` (khóa mới `radial_menu_corner`, mặc định 100%); mặc định mới: tên tắt, mờ tắt, nền nút tắt, độ trong suốt 50%, kích thước nút 40dp (40–80).
- `FloatBallService.kt`: bỏ chặn `widgetPopupEnabled`; mặc định cử chỉ mới; `showRadialMenu` đọc ô, dựng nút theo ô cố định (vòng ngoài hàng 0–6, vòng trong hàng 1–5), bo góc theo `radialMenuCornerPercent`; thêm `showRadialMenuEmptyDialog` (Tiêu đề “Chưa gán hành động” + nút Thêm mở bộ chọn, thêm vào ô 9).
- `GestureSettingsActivity.kt`: viết lại `renderRadialMenuSettings` thành 4 khối theo thứ tự tên → mờ → lưới nút + khu vực chỉnh bóng → nền bảng; thêm `radialSlotCell` (ô vuông, icon trên, tên 2 dòng, giữ để kéo, x để xóa, chạm để chọn/gán) và `sliderBlock`; bỏ tự mở cài đặt khi gán RADIAL_MENU; cập nhật cử chỉ mặc định.
- `WidgetPickerActivity.kt`: thêm `EXTRA_RADIAL_SLOT`, ghi thẳng vào ô khi có slot, ngược lại thêm vào ô trống.
- `values/strings.xml`, `values-vi/strings.xml`: thêm chuỗi hộp thoại trống, “Bố trí nút”, “Khu vực chỉnh bóng lối tắt”, “Độ bo góc nút”, “Màu nền nút”.

### Chưa làm trong vòng này
- Chế độ sửa ngay trong menu vòng cung (x/kéo/+ và nhấn ngoài không đóng) — mục 8 phần sau.
- Dựng lại cài đặt bảng mở rộng (5 thanh dọc, nút chuông, lối tắt 8 ô) — mục 9 và 10.

### Kiểm chứng
- XML parse hợp lệ; số ngoặc `{`/`}` cân bằng ở các tệp đã sửa; máy không có JDK/SDK nên chưa biên dịch — chạy GitHub Actions.
- Trên máy: kiểm tra lưới 12 ô, kéo đổi ô, xóa, thêm; menu hiện đúng vị trí ô; hộp thoại khi chưa gán; mặc định cử chỉ mới sau khi cài mới (bản cũ giữ giá trị đã lưu).

## v36 — “Cài đặt chuông” gộp 3 chế độ + preset âm lượng cố định

### Yêu cầu (đã làm)
- Gộp 3 dòng chế độ chuông lẻ (bình thường / chỉ rung / im lặng) vào một mục tên “Cài đặt chuông”.
- Trong bộ chọn hành động, “Cài đặt chuông” có 4 dòng: 3 chế độ chuông trước, dòng 4 là “Cài đặt lẻ cố định âm lượng và chuông”.
- Dòng 4 mở bảng có 4 thanh trượt (Media, Gọi, Báo thức, Thông báo) và 3 nút chế độ chuông; nút ✓ “Lưu và áp dụng” thay cho nút mũi tên.
- Nhấn ✓ lưu giá trị vào chính hành động đang gán, áp dụng ngay và hiện thông báo nhỏ “Đã áp dụng chuông tùy chỉnh”.
- Lần gán lối tắt mới sẽ mở bảng mới và lưu riêng cho hành động đó; ghim ra màn hình chính thì chạm lối tắt là áp dụng preset đã lưu.

### Thay đổi trong mã
- `AssistiveCore.kt`: thêm `RingerPreset` và `RINGER_PRESET` (nhóm hành động). Mã hành động dạng `ringer_preset:<mode>:<media>:<call>:<alarm>:<notify>` (phần trăm 0–100, -1 = giữ nguyên). Thêm `ringerPresetId(...)`, `ringerPreset(action)`, `ringerPresetLabel(...)`, `applyRingerPreset(...)` (đặt 4 mức âm lượng bằng `setStreamVolume`, đặt chế độ chuông bằng `runCatching`, hiện toast); `dispatch` xử lý preset trước `when`; thêm dòng vào `orderedActions` và vào `SELECTABLE_ACTION_IDS` để ghim được lối tắt.
- `RingerPresetActivity.kt` (mới): 4 thanh trượt âm lượng (khởi tạo theo mức hiện tại của máy), 3 nút chế độ chuông, nút ✓ “Lưu và áp dụng”; trả mã hành động qua `EXTRA_PRESET`.
- `GestureSettingsActivity.kt`: thêm `pickRingerPreset(...)` dùng chung cho bộ chọn hành động và màn hình tạo lối tắt; xử lý kết quả `REQUEST_RINGER_PRESET` qua `pendingRingerPresetCommit`; nhãn/icon của hành động preset hiển thị đúng; thêm preset vào danh sách tính năng ghim.
- `ExpansionSettingsActivity.kt`: đổi tên thẻ thành “Cài đặt chuông” và thêm dòng “Cài đặt lẻ cố định âm lượng và chuông” mở `RingerPresetActivity`.
- `ActionGlyphView.kt`: icon `bell` cho `RINGER_PRESET`.
- `AndroidManifest.xml`: khai báo `.RingerPresetActivity`.
- Chuỗi mới ở `values/strings.xml` và `values-vi/strings.xml`.

### Kiểm chứng
- XML (2 tệp chuỗi + manifest) parse hợp lệ; ngoặc cân bằng ở các tệp Kotlin đã sửa; chưa biên dịch vì máy không có JDK/SDK.
- Trên máy: gán “Cài đặt chuông” cho một cử chỉ, chọn chế độ lẻ và kiểm tra áp dụng; chọn dòng 4, kéo thanh, chọn chế độ, nhấn ✓ và xem toast; ghim lối tắt ra màn hình chính rồi chạm thử.

## v37 — Sửa vòng ngoài/vòng trong và làm mờ nút; dựng lại cài đặt bảng mở rộng

### Yêu cầu (đã làm)
- Menu vòng cung bị ngược so với cài đặt: ô ngoài phải là 7 ô ở vòng lớn, ô trong là 5 ô ở vòng nhỏ như lưới cài đặt.
- Làm mờ khu vực nút chỉ đúng khi nút tròn; khi đổi sang nút vuông/bo góc nhẹ lại phải tắt mờ. Cần mờ theo đúng hình nút.
- Cài đặt bảng mở rộng: 5 thanh dọc một hàng, mỗi ô có icon, tên (2 dòng), công tắc, nút giữ để kéo; lối tắt 8 ô (4 trên, 4 dưới) với x góc trên phải, nút kéo góc dưới trái.

### Thay đổi trong mã
- `FloatBallService.kt`: `computeRadialLayout` đổi chỉ số vòng — ô 0–6 (vòng ngoài) dùng bán kính ngoài, ô 7–11 (vòng trong) dùng bán kính trong. Độ mờ từng nút (`radialButtonBackdrop`) dùng cùng góc bo với nút vẽ ra: `radialMenuItemSize/2 × radialMenuCornerPercent%` (tính bằng dp) thay cho `popupPanelCorner`, nên mờ đúng từ vuông đến tròn.
- `ExpansionSettingsActivity.kt`: `sliderCard` thành một hàng 5 ô dọc (`sliderCell`: icon, tên 2 dòng, công tắc ẩn/hiện, nút giữ kéo đổi thứ tự — `sliderOrder`/`reorderSliders`); `shortcutCard` thành lưới 4×2 (`shortcutCell`: icon, tên 3 dòng, x góc trên phải, nút giữ góc dưới trái, kéo đổi chỗ — `swapShortcuts`); thêm `startOrderDrag`, import `ClipData`, `Build`.

### Chưa làm
- Chế độ sửa ngay trong menu vòng cung (x/kéo/+ và nhấn ngoài không đóng).
- Ô “Nút chế độ chuông” trong cài đặt chưa đổi sang kiểu ô thanh dọc như các thanh âm lượng.

### Kiểm chứng
- XML parse hợp lệ; ngoặc cân bằng; chưa biên dịch.
- Trên máy: mở menu vòng cung — vòng ngoài phải có 7 nút ở xa bóng, vòng trong 5 nút; bật mờ và đổi độ bo góc để xem vùng mờ đổi hình theo nút; mở Cài đặt → Bảng mở rộng để kéo đổi thứ tự thanh và lối tắt.

## v38 — Sửa ngay trong menu vòng cung + ô nút chuông kiểu thanh

### Yêu cầu (đã làm)
- Nhấn giữ khi menu vòng cung đang mở để vào chế độ sửa ngay trên menu.
- Trong chế độ sửa: nút có x ở góc trên phải, biểu tượng giữ ở góc trên trái để kéo; ô trống hiện dấu +; kéo sang ô trống thì chuyển vào, kéo sang ô có nút thì đổi chỗ; nhấn ngoài không đóng; nhấn lại bóng nổi để lưu và đóng.
- Ô “Nút chế độ chuông” trong cài đặt bảng mở rộng đổi sang kiểu ô như các thanh: icon, tên 2 dòng, công tắc.

### Thay đổi trong mã
- `FloatBallService.kt`: thêm `radialEditMode`; `computeRadialLayout(..., includeEmpty)` dựng thêm ô trống bằng mục `__empty_slot__` mang chỉ số ô; chế độ sửa tắt mờ tùng nút để kéo thả trong một cửa sổ; thêm `rebuildRadialMenu`, `openRadialSlotPicker`, `startRadialSlotDrag`, `attachRadialDrop`; nhấn giữ nền menu để vào chế độ sửa, nhấn ngoài bị bỏ qua, nhấn bóng tắt chế độ sửa và đóng; xoá ô bằng x, kéo đổi chỗ bằng `moveRadialMenuSlot`.
- `ActionGlyphView.kt`: icon `plus` cho ô trống.
- `ExpansionSettingsActivity.kt`: thẻ “Cài đặt chuông” hiển thị một ô kiểu thanh (icon, tên, công tắc bật/tắt cả thanh) và giữ dòng “Cài đặt lẻ cố định âm lượng và chuông”.

### Chưa làm
- Kéo ô trong menu vòng cung chưa hỗ trợ thả vào vùng nút riêng khi đang bật mờ từng nút (chế độ sửa tự tắt mờ từng nút).

### Kiểm chứng
- XML hợp lệ; ngoặc cân bằng; chưa biên dịch.
- Trên máy: mở menu vòng cung, nhấn giữ nền để vào sửa, thử x, +, kéo đổi chỗ, nhấn ngoài và nhấn bóng để thoát; xem ô chuông trong Cài đặt → Bảng mở rộng.

## v39 — Cân khoảng cách menu vòng cung + ô chuông/lối tắt kiểu ô

### Yêu cầu (đã làm)
- Menu vòng cung: vòng ngoài thưa, vòng trong đè lên nhau — chỉnh lại cho khoảng cách hai vòng đều nhau.
- Cài đặt → Bảng mở rộng: công tắc trong ô thanh cân giữa, tăng khoảng cách tới nút giữ kéo để tránh bấm nhầm.
- “Cài đặt chuông”: 3 ô chuông/rung/im lặng bật tắt riêng, mỗi ô có nút giữ kéo; bỏ dòng “Cài đặt lẻ cố định âm lượng và chuông”.
- “Lối tắt cạnh nút chuông”: 2 ô một hàng, nút hoán đổi góc trên trái, nút x góc trên phải.
- Lưới lối tắt bảng: nhấn giữ được ở mọi chỗ trong ô trừ vùng nút x; áp dụng cùng cách cho mọi nút kéo được.

### Thay đổi trong mã
- `FloatBallService.kt`: `computeRadialLayout` tính bán kính theo một “chord” chung `itemSize + 10dp`; bán kính ngoài = max(thanh trượt, chord/sin(arcSpan/12)); bán kính trong = bán kính ngoài − chord; bước góc vòng trong suy ra từ bán kính trong nên hai vòng có khoảng cách bằng nhau; dùng `span` chung khi cắt theo màn hình; `placeItem` nhận tỉ lệ 0–1.
- `ExpansionSettingsActivity.kt`: `centeredSwitch` bọc công tắc trong FrameLayout căn giữa; thêm khoảng đệm 12dp trước nút giữ; `ringerCard`/`ringerCell` thành 3 ô riêng, kéo đổi thứ tự bằng `reorderRinger`; bỏ dòng “Cài đặt lẻ…” khỏi màn hình này; `quickToggleCard`/`quickToggleCell` thành 2 ô một hàng có hoán đổi và x ở hai góc trên; `shortcutCell` nhấn giữ cả ô; mọi nút dùng `startOrderDrag(view, id)` + `attachDrop` đọc id từ `clipData`.
- `GestureSettingsActivity.kt`: ô bố trí menu vòng cung nhấn giữ cả ô để kéo; thả đọc chỉ số nguồn từ `clipData`.

### Chưa làm
- Chưa biên dịch trên máy này (không có JDK/Android SDK).

### Kiểm chứng
- Ngoặc `{`/`}` cân bằng ở 3 tệp Kotlin đã sửa; XML không đổi.
- Trên máy: xem khoảng cách hai vòng menu, căn công tắc trong ô thanh, kéo 3 ô chuông và 2 ô nút nhanh, giữ ô lối tắt bảng để đổi chỗ.

## v40 — Đồng bộ mờ nút menu vòng cung + nhấn giữ mở cài đặt + bôi tối ô khi kéo

### Yêu cầu (đã làm)
- Hai nút trên cùng hàng ngoài của menu vòng cung trông tối/lạc kiểu so với các nút khác — làm cho mọi nút cùng kiểu mờ.
- Bỏ cơ chế nhấn giữ để vào chế độ sửa trên menu vòng cung; nhấn giữ khi menu đang mở sẽ mở trang cài đặt menu vòng cung.
- Thêm công tắc bật/tắt “Nhấn giữ khi menu đang mở để vào cài đặt” (mặc định bật). Tắt thì nhấn giữ sẽ đóng menu.
- Khi nhấn giữ nút di chuyển ở các cài đặt (menu vòng cung, bảng mở rộng, chọn icon bóng nổi, danh sách bảng), ô nguồn tối lại kèm viền màu nhấn cho đến khi thả xong.

### Thay đổi trong mã
- `FloatBallService.kt`: xoá `radialEditMode`, `rebuildRadialMenu`, `openRadialSlotPicker`, `startRadialSlotDrag`, `attachRadialDrop`, `RADIAL_EMPTY_TYPE`, tham số `includeEmpty`, nút x/grip và ô trống trên menu; thêm `openRadialMenuSettings()` mở `GestureSettingsActivity` với `EXTRA_RADIAL_MENU_SETTINGS`; nhấn giữ nền menu gọi hàm này khi công tắc bật, ngược lại đóng menu; `showRadialActionButton` phủ một lớp màu sáng 17% + viền mảnh lên mọi nút để nút trên nền tối không bị lạc.
- `AssistiveCore.kt`: thêm khoá `radial_long_press_settings`, `radialMenuLongPressSettings` (mặc định true), `setRadialMenuLongPressSettings`.
- `GlassUi.kt`: thêm `dragSurface(context, radiusDp)` — nền tối + viền màu nhấn.
- `GestureSettingsActivity.kt`: thêm công tắc nhấn giữ vào thẻ bố trí; bôi tối ô khi bắt đầu kéo, trả nền ở `ACTION_DRAG_ENDED`.
- `ExpansionSettingsActivity.kt`, `FloatBallSettingsActivity.kt`, `WidgetPanelSettingsActivity.kt`: bôi tối ô/ hàng đang kéo, trả nền gốc khi thả xong.

### Chưa làm
- Chưa biên dịch trên máy này (không có JDK/Android SDK).

### Kiểm chứng
- Ngoặc cân bằng ở 7 tệp Kotlin đã sửa; XML hợp lệ.
- Trên máy: mở menu vòng cung xem 2 nút trên cùng đã đồng bộ; nhấn giữ nền menu mở trang cài đặt menu vòng cung; tắt công tắc rồi thử lại; kéo ô ở từng màn cài đặt xem ô nguồn có tối đi.

## v41 — Nền nút menu vòng cung đồng nhất (2 nút trên cùng vẫn lệch)

### Yêu cầu (đã làm)
- Hai nút trên cùng hàng ngoài vẫn sáng/lệch kiểu mờ so với các nút khác khi nền phía sau sáng.
- Làm mọi nút cùng một kiểu nền, không phụ thuộc ảnh nền phía sau.

### Thay đổi trong mã
- `FloatBallService.showRadialActionButton`: dựng nền nút thành 3 lớp — ảnh nền mờ (nếu có), lớp phủ tối `argb(200, 20, 30, 46)`, rồi lớp sáng 44 + viền mảnh. Mọi nút dùng chung một bộ lớp, nên nút trên nền sáng không còn nhạt hơn nút bên cạnh.
- `FloatBallService.showRadialMenu`: trước khi tạo nút mới, gọi `dismissRadialActionDialogs()` để bỏ nút còn sót của lần mở trước (nguyên nhân hai nút bị lẫn kiểu nền cũ).

### Chưa làm
- Chưa biên dịch trên máy này (không có JDK/Android SDK).

### Kiểm chứng
- Ngoặc `{`/`}` cân bằng ở `FloatBallService.kt` (1125/1125); không đổi XML.
- Trên máy: mở menu vòng cung ở vị trí có ảnh nền sáng, xem tất cả nút cùng một độ mờ; mở/đóng menu liên tục xem không còn nút chồng lệch.

## v42 — Nhấn giữ bóng nổi khi menu vòng đang mở + icon app/lối tắt trong cài đặt menu vòng

### Yêu cầu (đã làm)
- Nhấn giữ bóng nổi khi menu vòng cung đang mở không có tác dụng — nay sẽ mở cài đặt menu vòng cung.
- Ô app/lối tắt trong bố trí menu vòng cung chỉ hiện icon chung — nay hiện đúng icon app hoặc icon lối tắt.

### Thay đổi trong mã
- `FloatBallService.longPressRunnable`: kiểm tra `radialMenuRoot != null` trước mọi nhánh khác. Menu đang mở thì công tắc bật → `openRadialMenuSettings()`, công tắc tắt → `removeRadialMenu()`. Nhờ vậy giữ bóng nổi không còn kích hoạt hành động nhấn giữ thường (đèn pin).
- `GestureSettingsActivity.radialSlotIcon(item)`: dựng icon như `shortcutIcon` của bảng mở rộng — `PanelItemType.APP` lấy `getActivityIcon`, `PanelItemType.SHORTCUT` lấy `LauncherShortcut.shortcutIcon`, sau đó qua `IconPacks.resolve`; hành động khác giữ `ActionGlyphView`. `radialSlotCell` dùng hàm này thay cho glyph chung.

### Chưa làm
- Chưa biên dịch trên máy này (không có JDK/Android SDK).

### Kiểm chứng
- Ngoặc `{`/`}` cân bằng: `FloatBallService.kt` 1128/1128, `GestureSettingsActivity.kt` 313/313.
- Trên máy: mở menu vòng, giữ bóng nổi xem có mở trang cài đặt; mở trang bố trí nút xem ô "Máy tính" và ô app/lối tắt đã có icon thật.

## v43 — Menu vòng cung dùng một cửa sổ, mỗi nút tự cắt ảnh nền mờ (nguyên nhân: giới hạn 10 cửa sổ mờ)

### Yêu cầu (đã làm)
- Hai ô trên cùng của menu vòng cung không mờ như các ô khác. Người dùng thử xoá 1 ô thì 1 ô gần trên cùng có mờ lại, xoá 2 ô thì mờ hết.
- Kiểm tra xem có phải do giới hạn số lượng cửa sổ mờ không, sửa nếu được.

### Nguyên nhân
- Mỗi nút là một `Dialog` riêng, và mỗi cửa sổ xin làm mờ nền. AOSP giới hạn số yêu cầu làm mờ trên một màn hình là **10** và chỉ giữ 10 cửa sổ trên cùng (commit `Don't blur too many layers`, frameworks/native). Menu có 12 nút nên 2 nút bị bỏ mờ — đúng 2 ô trên cùng. Xoá bớt ô thì số cửa sổ xuống dưới 10 nên mờ lại.

### Thay đổi trong mã
- `FloatBallService`: bỏ hẳn 12 cửa sổ nút (`showRadialActionButton` đã xoá). Mọi nút vẫn nằm trong cửa sổ menu vòng cung duy nhất.
- Thêm `radialPlate(backdrop, cornerPx)` (lớp ảnh nền mờ → lớp tối `argb(200, 20, 30, 46)` → lớp sáng + viền) và `radialPlateCorner(itemSize)`.
- `showRadialMenu`: khi tách nền mờ từng nút, đặt nền `radialPlate(null, ...)` và `alpha = 0`, gom vào `pendingRadialButtons`. Sau khi cửa sổ hiện, chụp một khung hình bằng Trợ năng, cắt ảnh mờ cho từng nút rồi gắn `radialPlate(crop, ...)` và cho hiện dần. Hết 700 ms mà chưa có khung hình thì hiện nút với nền tối (vẫn đồng đều). Không cần Trợ năng thì hiện ngay.
- `repositionRadialMenu`: bỏ nhánh di chuyển từng `Dialog`; nút nằm trong cửa sổ chung nên cửa sổ di chuyển là đủ.
- Cửa sổ menu vẫn đặt bán kính mờ gốc = 0 khi tách nền mờ từng nút (`radialButtonsSeparateBlur`), nên không xin thêm cửa sổ mờ nào.

### Chưa làm
- Chưa biên dịch trên máy này (không có JDK/Android SDK).

### Kiểm chứng
- Ngoặc `{`/`}` cân bằng ở `FloatBallService.kt` (1110/1110), ngoặc tròn 3827/3827.
- Trên máy: mở menu vòng cung đủ 12 ô, xem cả 12 nút cùng độ mờ; thử thêm/bớt ô; thử khi tắt Trợ năng (nút hiện nền tối, không mờ); kéo bóng nổi khi menu mở xem menu đi theo.

## v44 — Nhấn giữ ô trống hiện bút + chọn ô tạm bôi đen + nút sửa chỉ hiện khi chọn

### Yêu cầu (đã làm)
- Nhấn giữ ô trống trong bảng tiện ích và bảng thanh bên: nút nổi là icon bút của chế độ sửa, không còn là dấu cộng.
- Nhấn nút bút: vào chế độ sửa, ô trống đó được tạm tô đen (bo góc nhẹ, viền trắng).
- Trong chế độ sửa, chạm ô trống khác thì ô đen chuyển sang ô đó.
- Mở chế độ sửa từ nhấn giữ bóng nổi hoặc vuốt mép thanh bên: chưa có ô đen, thêm mới vào ô trống đầu tiên như cũ; chạm ô trống nào thì ô đó tô đen.
- Có ô đen mà nhấn "+" trong hộp công cụ: mục mới thay vào đúng ô đó, ô đen biến mất.
- Có ô đen mà chạm vào widget/app đã có: ô đen bỏ đi, mục đó được chọn.
- Chế độ bút mặc định: chỉ mục được chạm mới hiện nút xoá / tỉ lệ / di chuyển. Chế độ chỉ xoá, chỉ tỉ lệ, chỉ di chuyển: mọi mục hiện nút tương ứng.
- Nút của mục được chọn nổi trên các mục khác.
- Nhấn nút di chuyển ở chế độ bút: mọi mục hiện nút di chuyển để đổi nhanh mục cần di chuyển; đóng hộp di chuyển (hoặc nhấn lại nút của mục đang di chuyển) thì về chế độ cũ.

### Thay đổi trong mã
- `FloatBallService`: thêm `popupEditCellPosition`, `popupSelectedItemId`, `popupMoveAll`, `popupBlankCells`, `popupItemHolders`, `popupItemData`.
- `populateWidgetList`: ghi nhớ ô trống và holder từng mục; ô đã có mục thì bỏ chọn; ô trống nhận chạm để `selectPopupEditCell`.
- `enterPanelEditMode(cell)` nhận ô cần chọn; `exitPanelEditMode` đặt lại mọi trạng thái chọn.
- `createPopupItem`: thêm lớp trong suốt bắt chạm để chọn mục (`onPopupItemTapped`) thay cho việc hiện nút ngay.
- `applyPopupItemControls` thay `showPopupItemControls`: chọn nút theo chế độ, nâng `elevation` cho mục được chọn và cho holder.
- `onPopupMoveTap` + `openPopupMoveDialog`: đổi nhanh mục cần di chuyển.
- `showInlineEditButton` (trước là `showInlineAddButton`): icon `pencil`, mở chế độ sửa tại ô.
- Nút "+" trong hộp công cụ dùng `popupEditCellPosition` nếu có.
- `PanelEditDialogs.isMoveShowing()`.

### Chưa làm
- Chưa biên dịch trên máy này (không có JDK/Android SDK).

### Kiểm chứng
- Ngoặc `{`/`}` cân bằng ở `FloatBallService.kt` (1210/1210) và `PanelEditDialogs.kt` (98/98).
- Trên máy: nhấn giữ ô trống xem nút bút; chạm bút rồi chạm ô trống khác; nhấn "+" khi có ô đen; chạm widget khi có ô đen; xem nút chỉ hiện ở mục được chạm; nhấn nút di chuyển để đổi mục.

## v45 — Xem trước bảng kéo được trong phạm vi + đổi tab/kéo dài mép của bảng thanh bên

### Yêu cầu (đã làm)
- Xem trước bảng trong cài đặt vẫn vẽ theo tỉ lệ đã chọn, nhưng kéo được lên/xuống/trái/phải bên trong phạm vi bảng, nên mục nằm ngoài phạm vi vẫn sửa/xoá được như lúc mở bảng thật.
- Kéo từ mép vào khi bảng thanh bên đang mở: đổi sang tab kế tiếp nếu có từ 2 bảng trở lên; nếu chỉ 1 bảng thì không làm gì.
- Nhấn giữ vùng mép ngoài của nút thanh bên: vào chế độ sửa; nhấn giữ lần nữa để thoát. Nhấn bóng nổi tạm thời cũng thoát chế độ sửa.

### Thay đổi trong mã
- `WidgetPanelSettingsActivity`: `renderPreview` thay hai `ScrollView` lồng nhau bằng `previewViewport` (khung nhìn đúng phạm vi bảng) và `previewContent` (lưới giữ tỉ lệ). Thêm `applyPreviewPan()`, `previewPanX/Y`, `previewPanCenter`, `previewPanPage`.
- Viewport đo nội dung không giới hạn chiều cao, chặn cha cuộn khi đang kéo, kéo để dịch nội dung và kẹp trong biên; đổi bảng thì về giữa/trên.
- `FloatBallService`: `beginEdgePanelDragInternal` gọi `switchToNextSidePanel()` thay cho vào chế độ sửa; `switchToNextSidePanel()` dựng lại bảng vẫn bám mép, giữ `sidePanelOpen`.
- Thêm `toggleSidePanelEditMode()` / `toggleSidePanelEditModeInternal()`.
- `EdgeSidebar`: thêm `longPressRunnable`, `longPressFired`, `isOuterEdge()`; nhấn giữ ở dải ngoài của thanh mới kích hoạt, kéo hoặc nhấc tay thì huỷ.

### Chưa làm
- Chưa biên dịch và chưa chạy trên máy (không có JDK/Android SDK).

### Kiểm chứng
- Ngoặc `{`/`}` cân bằng: `WidgetPanelSettingsActivity.kt` 349/349, `EdgeSidebar.kt` 205/205, `FloatBallService.kt` 1215/1215.
- Trên máy: đặt phạm vi bảng nhỏ hơn nội dung rồi kéo phần xem trước; mở bảng thanh bên có 2 bảng rồi kéo mép lần hai; thử với 1 bảng; nhấn giữ mép ngoài thanh để vào/thoát sửa; nhấn bóng nổi để thoát sửa.

## v46 — Bóng nổi thành nút "+" khi sửa + thoát sửa bằng nhấn giữ/chạm ngoài 2 lần

### Yêu cầu (đã làm)
- Vào chế độ sửa từ bảng thanh bên (nhấn giữ mép ngoài thanh) phải hiện đủ bóng nổi và hộp công cụ.
- Trong chế độ sửa, bóng nổi tạm ẩn, thay bằng nút "+" nền xanh bo tròn.
- Nhấn nút "+": thêm widget/app/lối tắt/hành động. Kéo nút "+": di chuyển nút, hộp công cụ đi theo ở trên. Nhấn giữ nút "+": thoát chế độ sửa.
- Nhấn giữ ô đen đang chọn hoặc widget/app/lối tắt đang chọn: thoát chế độ sửa.
- Chạm 2 lần liên tiếp ra ngoài bảng khi đang sửa: lưu và thoát (một lần chạm chỉ hiện nhắc).
- Bỏ nút "+" trong hộp công cụ (đã chuyển xuống nút bóng nổi).
- Áp dụng cho cả bảng tiện ích và bảng thanh bên.

### Thay đổi trong mã
- `FloatBallIconView`: thêm `addState`, `setAddState()`, `drawAddGlyph()`; `showFloatBall` đặt trạng thái theo `popupEditMode`.
- `handleTap`: khi đang sửa thì mở `showPopupAddOptions` (ô đen nếu có, không thì ô trống đầu tiên) thay vì thoát sửa.
- `enterPanelEditMode`: tạo bóng nếu thiếu, đưa lên trước, bật nút "+", rồi mới đồng bộ hộp công cụ; `exitPanelEditMode` tắt nút "+".
- `enterSidePanelEditMode`: tạo bóng sau khi vào chế độ sửa, đưa lên trước, đặt vị trí, đồng bộ hộp công cụ.
- `panelSwipeListener` ACTION_OUTSIDE: trong chế độ sửa, chạm lần hai trong thời gian double-tap thì `exitPanelEditMode()`; lần đầu hiện `panel_edit_tap_outside_hint`.
- Nhấn giữ ô đen đang chọn hoặc mục đang chọn: `exitPanelEditMode()`.
- `showPanelEditToolbar` / `refreshPanelEditToolbar` / `removePanelEditToolbar`: bỏ nút "+", bỏ `popupEditToolbarAdd`, `popupEditToolbarAddGlyph`.
- `strings.xml`, `values-vi/strings.xml`: thêm `panel_edit_tap_outside_hint`.

### Chưa làm
- Chưa biên dịch và chưa chạy trên máy (không có JDK/Android SDK).

### Kiểm chứng
- Ngoặc `{`/`}` cân bằng: `FloatBallService.kt` 1222/1222, `EdgeSidebar.kt` 205/205.
- Trên máy: nhấn giữ mép ngoài thanh khi bảng thanh bên mở; xem nút "+" và hộp công cụ; nhấn "+" để thêm; kéo "+" xem hộp đi theo; nhấn giữ "+" và nhấn giữ ô đen để thoát; chạm ngoài 1 lần rồi 2 lần.

## v47 — Trả bóng nổi về như cũ, nút "+" trong hộp công cụ, sửa vị trí hộp ở bảng thanh bên

### Yêu cầu (đã làm)
- Bóng nổi trở lại là bóng bình thường (không đổi thành nút "+"). Nhấn bóng khi đang sửa: lưu và thoát sửa như bản cũ.
- Hộp công cụ thu gọn có 2 nút: trên là nút chế độ sửa đang chọn, dưới là nút "+" thêm widget/app/lối tắt/hành động. Mở rộng thì nút "+" nằm dưới cùng.
- Lỗi: vào sửa rồi nhấn cử chỉ quay lại (back) để đóng bảng thì bóng nổi bị kẹt ở trạng thái cũ. Nay đóng bảng sẽ đặt lại trạng thái sửa và tạo lại bóng ở vị trí đã lưu với icon bình thường.
- Bảng thanh bên: hộp công cụ đứng cạnh bóng, ở nửa màn hình đối diện bảng, không bị bảng che.
- Ô đen được chọn: đen trong suốt 50% (`argb(128,0,0,0)`), viền trắng cũng trong suốt 50% (`argb(128,255,255,255)`).

### Thay đổi trong mã
- Xoá `FloatBallIconView.addState`, `setAddState()`, `drawAddGlyph()`, nhánh vẽ nút "+"; xoá mọi lời gọi `setAddState`.
- `handleTap`: khi đang sửa thì gọi `exitPanelEditMode()`.
- `showPanelEditToolbar`: tạo `popupEditToolbarAdd` (nút tròn xanh, glyph `plus`), mở `showPopupAddOptions` với ô đen hoặc ô trống đầu tiên; `refreshPanelEditToolbar` thêm nút "+" dưới các nút chế độ và tính lại chiều cao; `removePanelEditToolbar` xoá tham chiếu.
- `updatePanelEditToolbarPosition`: khi `sidePanelToolsBallBorrowed()` thì đặt hộp cạnh bóng về phía nửa màn hình tự do, giữa theo chiều dọc.
- `enterSidePanelEditMode`: đặt bóng vào nửa đối diện trước khi đồng bộ hộp công cụ; thử tạo lại bóng nếu vẫn thiếu.
- `dialog.setOnDismissListener` (bảng): nhớ `wasEditing`, đặt lại ô/mục đã chọn và `editOutsideTapAt`; nếu đang sửa thì `removeFloatBall()` trước `keepFloatBallAvailable()` để bóng trở về vị trí lưu với icon thường.
- `editCellBackground`: đổi màu nền và viền sang alpha 128.

### Chưa làm
- Chưa biên dịch và chưa chạy trên máy (không có JDK/Android SDK).

### Kiểm chứng
- Ngoặc `{`/`}` cân bằng: `FloatBallService.kt` 1232/1232; không còn tham chiếu `addState`/`setAddState`/`drawAddGlyph`.
- Trên máy: vào sửa rồi nhấn back; xem bóng nổi về icon cũ; xem hộp công cụ có bút đang chọn và nút "+" bên dưới; nhấn bóng để thoát sửa; nhấn giữ mép ngoài thanh xem hộp công cụ nằm đối diện.

## 2026-12-21 (3)

### Yêu cầu
- Kiểm tra sao lưu có lưu hết không.
- "Khi chạm ngoài bảng" có thêm lựa chọn riêng cho bảng thanh bên; thanh trượt sáng hơn.
- Cài mới giống ảnh: màu sắc, độ trong suốt, bật/tắt, cài đặt; lần đầu có sẵn widget nhạc của app, các bảng tạo sau để trống trừ khi nhấn copy.

### Thay đổi trong mã
- `AssistiveCore.kt`: thêm target `side` (`outside_panel_side`, `outside_side_action`) cho "Khi chạm ngoài bảng".
- `AssistiveCore.kt`: mặc định mới `showPanelLabels = true`, `panelFreeMode = true`, `landscapeWidgetLayoutEnabled = true`.
- `AssistiveCore.kt`: mặc định bảng thanh bên: 2 cột × 8 hàng, ô 80dp, phạm vi 2×6, bo góc 40dp, viền 0.5dp/25%, bật làm mờ trong phạm vi bảng.
- `AssistiveCore.kt`: `seedFirstPanelWidget()` gắn widget nhạc của app (`GlassMusicWidget`, 2×2) vào bảng tiện ích đầu tiên đúng một lần lúc cài mới; `handleRestoreResult()` xử lý `REQUEST_SEED_BOARD`.
- `MainActivity.kt`: gọi `AppPrefs.seedFirstPanelWidget(this)` trong `onResume`.
- `FloatBallService.kt`: `outsidePanelMode()` dùng cài đặt riêng `side` khi bảng thanh bên đang mở.
- `AdvancedSettingsActivity.kt`: thêm dòng "Bảng thanh bên" vào trang "Khi chạm ngoài bảng".
- `EdgeSidebar.kt`: mặc định mới cho thanh bên (bật, màu 21/36/56, viền bật màu 124/190/255, dài 55dp, dày 5dp, vùng chạm 15dp; ngang: dài 50dp, dày 5dp, chạm 15dp, vị trí 30%); thanh trượt vị trí có rãnh trắng sáng và núm viền trắng.
- `GlassUi.kt`: rãnh thanh trượt sáng hơn (alpha 72).

### Chưa làm
- Chưa biên dịch, chưa chạy máy (không có JDK/Android SDK).
- Widget nhạc lần đầu cần hệ thống xác nhận bind một lần; nếu máy chặn thì bảng vẫn trống.

## 2026-12-21 (4)

### Yêu cầu
- Cài mới KHÔNG tự bật bóng nổi, KHÔNG tự bật thanh bên; người mới bật thủ công.
- Bảng đầu tiên lúc cài mới có cả Widget nhạc (2×2) và widget Âm lượng ngang (2×1) như ảnh.
- Thêm hành động "Bật/tắt thanh bên" vào danh sách hành động.
- Nâng phiên bản 0.3.0 → 0.4.0.

### Thay đổi trong mã
- `EdgeSidebarPrefs.enabled`: mặc định lại `false` (bóng nổi vốn đã mặc định `false`).
- `AppPrefs.FIRST_PANEL_SEED`: danh sách 2 widget của app (`GlassMusicWidget` 2×2, `GlassVolumeHorizontalWidget` 2×1); `seedFirstPanelWidget()` gắn lần lượt, đếm bằng `first_panel_seeded_count`; người dùng cũ (đã có `portrait_panels` mà chưa seed) được bỏ qua.
- `ActionDispatcher.TOGGLE_SIDEBAR = "toggle_sidebar"`: thêm vào `SELECTABLE_ACTION_IDS` và thứ tự hành động; bật khi chưa có quyền hiển thị trên ứng dụng khác thì báo lỗi, ngược lại bật/tắt và `EdgeSidebarHost.sync`.
- `ActionGlyphView`: glyph `panel-right`; `QuickSettingsTiles`: trạng thái hoạt động + cần quyền overlay; `FloatBallService.launchExpansionShortcut`: đóng bảng trước khi đổi thanh bên.
- Chuỗi `action_toggle_sidebar` cho cả `values` và `values-vi`.
- `app/build.gradle.kts`: `versionCode 40`, `versionName "0.4.0"`.

### Chưa làm
- Chưa biên dịch, chưa chạy máy (không có JDK/Android SDK).
- Lần cài mới có thể hiện hộp thoại xác nhận bind widget của hệ thống một lần.

## 2026-12-22 (1)

### Yêu cầu
- Widget lần cài mới phải nằm trong bảng thanh bên (bảng riêng), không phải bảng tiện ích; tỉ lệ 2×2 cho widget nhạc (khung bìa tròn) và 2×1 cho widget âm lượng.
- Bảng thanh bên lúc cài mới phải tồn tại (không bị dùng chung với bảng tiện ích).
- Hoạt ảnh kéo từ mép để mở bảng thanh bên mượt hơn: bảng bám tay ngay, thả tay không giật, chuyển động chậm và nhẹ hơn một chút.
- Thêm hiệu ứng khi kéo bảng thu về mép để đóng: bảng mờ dần khi về mép.

### Thay đổi trong mã
- `AppPrefs.savedSidePanelPages()`: lần cài mới lưu sẵn trang mặc định của bảng thanh bên (`portrait_side_panels`), nên bảng thanh bên có trang riêng.
- `seedFirstPanelWidget()` / `addSeedWidget()` / `handleRestoreResult()`: gắn widget nhạc 2×2 và âm lượng 2×1 vào **bảng thanh bên** (`side = true`) thay vì bảng tiện ích.
- `FloatBallService.prepareEdgePanelInternal()` + `EdgeSidebar`: lúc chạm xuống dải mép, bảng thanh bên được dựng sẵn ngoài mép (ẩn), nên lần di tay đầu tiên đã kéo được bảng; chạm không kéo thì bảng được bỏ.
- `applySideSlide()`: thêm alpha cửa sổ `0.15 + 0.85 × tiến độ`, nên bảng mờ dần khi trượt về mép.
- `animateSideSlide()`: dùng `ValueAnimator` có thể huỷ, thời lượng 240–280ms co theo quãng đường, `DecelerateInterpolator(1.5f)` khi mở và `1.1f` khi đóng.
- `EdgeSidebar.nudgeStrip()`: dời dải bằng `translationX` thay vì `updateViewLayout` mỗi lần di tay; `releaseStrip()` cho dải trượt về chỗ cũ trong 180ms.
- `FloatBallService.hideFloatBallForSidePanel()`: bóng nổi tạm rời chỗ khi bảng kéo ra đã mở xong (bảng dựng lúc chạm xuống không giấu bóng ngay).

### Chưa làm
- Chưa biên dịch, chưa chạy máy (không có JDK/Android SDK trên máy này).
- Người dùng cũ đã có dữ liệu bảng sẽ không được gắn lại widget; cần xoá dữ liệu ứng dụng để thử lần cài mới.

## 2026-12-22 (2)

### Yêu cầu
- Chế độ chỉnh nút riêng cho màn hình ngang không được đổi bảng: vẫn dùng bảng dọc, chỉ dùng bảng ngang khi bật "Bố cục riêng cho chế độ ngang" trong cài đặt bảng.
- Thanh điều khiển: tắt một thanh không được đẩy nó xuống cuối hàng; bật lại phải về đúng chỗ; chỉ nhấn giữ di chuyển mới đổi thứ tự.
- "Khi chạm ngoài bảng": gộp "Bảng mở rộng" với thanh trượt sáng thành một mục "Bảng mở rộng và thanh trượt sáng", dùng chung.
- Màu nền: chạm bảng màu đề cử phải đổi tất cả (màu nhấn, thanh trượt, chữ, icon), rồi vẫn đổi riêng được; chọn bảng màu khác thì áp dụng lại cả bộ.
- Đổi chữ "Khôi phục" thành "Khôi phục chủ đề đã chọn" (về màu của chủ đề đang chọn, không phải màu gốc lúc cài).
- Thêm bảng màu "Đen trắng"; màu mặc định lúc cài vẫn là Aurora.

### Thay đổi trong mã
- `AppPrefs.panelUsesLandscape()`: dọc/ngang chỉ theo `landscapeWidgetLayoutEnabled`; `FloatBallService.usesLandscapeLayout()` dùng hàm này, bỏ phụ thuộc `EdgeSidebarPrefs.landscapeEnabled`.
- `EdgeSidebarSettingsActivity`: tóm tắt bảng, danh sách chọn bảng, "Mở cài đặt bảng" dùng `panelUsesLandscape`; chú thích chế độ ngang ghi rõ bảng vẫn dùng chung.
- `WidgetPanelSettingsActivity`: tab dọc/ngang và gạt "Bố cục riêng cho chế độ ngang" hiện cho cả bảng thanh bên.
- `AppPrefs.expansionSliderOrder()` / `setExpansionSliderOrder()` + khóa `expansion_slider_order`: giữ thứ tự đủ 5 thanh, kể cả thanh đang tắt; `expansionSliders()` xếp theo thứ tự này, tự lưu thứ tự cũ lần đầu.
- `ExpansionSettingsActivity`: hiển thị và kéo thả theo `expansionSliderOrder`.
- `FloatBallService.outsidePanelMode()`: thêm `OverlaySurface.BRIGHTNESS` dùng chung lựa chọn với `"expansion"`; nhãn trong `AdvancedSettingsActivity` thành "Bảng mở rộng và thanh trượt sáng".
- `AppThemes.apply()`: xóa màu đã đổi riêng (`resetThemeColors`) rồi áp cả bảng màu đề cử; thêm `AppTheme(key = "mono", label = "Đen trắng")`.
- `AppPrefs.resetThemeDetails()`: bỏ màu nhấn/thanh trượt/chữ/icon đã đổi, giữ chủ đề và nền; `ThemeSettingsActivity` đổi tiêu đề và nút thành "Khôi phục chủ đề đã chọn".

### Chưa làm
- Chưa biên dịch, chưa chạy máy (không có JDK/Android SDK).

## 2026-12-22 (3)

### Yêu cầu
- Hoạt ảnh mở/đóng bảng thanh bên khi kéo từ mép vẫn khựng; làm lại toàn bộ hoạt ảnh giống Smart Edge (vuốt từ mép, bảng bám tay, thả tay thì lò xo mềm).

### Thay đổi trong mã
- `FloatBallService.applySideSlide()`: bỏ việc dời cửa sổ (`WindowManager.LayoutParams.x`) và đổi `alpha`/`dimAmount` cửa sổ mỗi khung hình; giờ chỉ đặt `translationX` cho **nội dung** bảng (`popupSlideView`). Cửa sổ luôn đứng yên ở chỗ gắn mép, nên mỗi lần di tay chỉ là một phép dời khi vẽ, không relayout cửa sổ và không tính lại blur.
- `showOverlayPanel()`: với bảng thanh bên, nền kính (`windowBackground`) được gắn vào `freeformContainer` (đi theo nội dung), nền cửa sổ để trong suốt; `popupSlideView` trỏ tới `freeformContainer`.
- `sidePanelBlurSuspended`: blur nền và làm tối màn hình chờ đến khi bảng vào chỗ (`suspendSidePanelBlur()` / `resumeSidePanelBlur()` / `finishSidePanelOpen()`); khi đang trượt thì `dimAmount = 0` và blur = 0.
- `animateSideSlide()`: đổi sang `androidx.dynamicanimation.SpringAnimation` (đã có trong `app/build.gradle.kts`) trên thuộc tính `sideSlideProgress`; mở dùng `STIFFNESS_LOW`, đóng dùng `STIFFNESS_MEDIUM`, `DAMPING_RATIO_NO_BOUNCY`; nhận vận tốc thả tay.
- `endEdgePanelDragInternal(inwardPx, velocityPx)`: vuốt nhanh (|v| > 1,8 lần bề rộng bảng mỗi giây) quyết định mở/đóng, vuốt chậm thì theo vị trí (≥ 28 % thì mở).
- `EdgeSidebar`: thêm `VelocityTracker` cho dải mép (`inwardVelocity()`), truyền vận tốc khi thả; `nudgeStrip()` chỉ ghi `translationX`, không tạo animator mỗi lần di tay.
- `cancelEdgePanelDrag()`, `handleSideSlideTouch()` và danh sách đóng bảng dùng `sideSlideSpring`/`popupSlideView`/`sidePanelBlurSuspended` mới.

### Chưa làm
- Chưa biên dịch, chưa chạy máy (không có JDK/Android SDK).

## 2026-12-22 (4)

### Yêu cầu
- Xoá toàn bộ phần quay màn hình và chụp màn hình: bỏ file, hành động, chuỗi, mã liên quan; chỉ còn ghi âm nền nhanh như trước; số file trở lại như cũ.
- Nút tạm dừng/tiếp tục và đóng khi ghi âm nền đổi sang bóng nổi + hộp 2 nút giống hộp công cụ của chế độ sửa bảng tiện ích (cùng kích thước, màu, bo góc; không có mũi tên mở rộng). Bóng chạm để ẩn/hiện hộp, kéo để di chuyển, giữ cũng ẩn/hiện hộp. Khi bóng đang tắt/ẩn mà bắt đầu ghi âm thì bóng tạm hiện lên, ghi âm xong trả lại trạng thái cũ.
- Bảng thanh bên: vùng mờ bị tràn ra ngoài bảng (ảnh người dùng), kéo đóng thì phần mờ còn lại; cần mượt nhưng không tràn mờ.

### Thay đổi trong mã
- Xoá `ScreenshotCapture.kt`, `QuickScreenRecordActivity.kt`; trả `BackgroundRecordingService.kt` và `RecordingSettingsActivity.kt` về bản trước khi thêm quay màn hình.
- `AndroidManifest.xml`: bỏ `QuickScreenRecordActivity`, quyền `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `foregroundServiceType` trở lại `microphone`.
- `AssistiveCore.kt`: bỏ `SCREENSHOT`, `SCREEN_RECORDING`, các hàm `screenRecording*`, chuỗi `action_screenshot`/`screen_record*`; `ActionGlyphView`, `QuickSettingsTiles`, `SettingsScreen`, `FloatBallService` bỏ các nhánh tương ứng.
- `BackgroundRecordingService`: bỏ thanh điều khiển riêng (`showControlBar`, `updatePauseButton`, `removeControlBar`, `controlButton` và các field). Trạng thái đi qua `FloatBallService.setRecordingControlsVisible(context, true, paused)` / `setRecordingControlsPaused()`.
- `FloatBallService`: thêm `enterRecordingControls()`, `exitRecordingControls()`, `showRecordingToolbar()` (2 nút tròn: tạm dừng/tiếp tục, dừng), `updateRecordingPauseState()`, `updateRecordingToolbarPosition()` (luôn trên bóng, dưới bóng nếu sát mép trên), `toggleRecordingToolbar()`. Bóng chạm/giữ để ẩn/hiện hộp; kéo bóng thì hộp bám theo.
- `showFloatBall()`: bỏ chặn khi đang ghi âm; khi `recordingControlsVisible` thì bỏ qua ẩn tạm, ẩn fullscreen và trạng thái tắt bóng.
- `ACTION_RECORDING_STARTED` / `ACTION_RECORDING_PAUSED` (mới) / `ACTION_RECORDING_STOPPED`; `setRecordingControlsVisible()` tự bật service khi bóng đang tắt (có quyền overlay), nên bóng tạm vẫn hiện.
- `applySideSlide()`: dời chính cửa sổ bảng (`WindowManager.LayoutParams.x`) thay vì `translationX` của nội dung. Kính, bo góc và blur luôn nằm đúng hình chữ nhật của bảng nên không tràn mờ; blur và làm tối vẫn tắt trong lúc trượt (`sidePanelBlurSuspended`) rồi bật lại khi bảng vào chỗ.
- `showOverlayPanel()`: bỏ việc gắn nền kính vào `freeformContainer` và để nền cửa sổ trong suốt; nền kính trở lại cửa sổ như bản cũ.
- `EdgeSidebar`: bỏ `setCovered()` (chỉ dùng cho chụp màn hình).

### Chưa làm
- Chưa biên dịch, chưa chạy máy (không có JDK/Android SDK trên máy này).
