# TouchAppLauncher

App Android native Kotlin dùng RecyclerView + Room để gọi app bằng danh sách tên app.

## Chức năng đã có

- Lấy toàn bộ app có icon launcher công khai bằng PackageManager.
- Lưu RoomDatabase bảng `apps` với 3 trường:
  - `PackageName`
  - `LastUseTime`
  - `AppName`
- Sắp xếp theo `LastUseTime` mới nhất, sau đó theo `AppName` ABC.
- Nhấn vào dòng tên app để mở app đó.
- Tìm app bằng ô nhập tay trên header.
- Ẩn/hiện menu.
- Tự sync lại khi quay về app và khi có cài/gỡ/thay đổi package lúc app đang mở.
- Có `LinearSnapHelper` để cuộn nhanh rồi dừng đúng item gần nhất.
- Layout dùng các drawable theo đúng tên bạn mô tả.

## Drawable cần thay bằng ảnh thật

Project đã có ảnh placeholder để build được ngay. Khi có ảnh thật, thay các file trong:

`app/src/main/res/drawable/`

Tên file cần giữ dạng chữ thường:

- `bg_screen_carbon.png`
- `bg_metal.png`
- `bg_item.png`
- `bg_cables.png`
- `bg_header_bar.png`
- `bg_bottom_metal.png`
- `bg_bottom_bar.png`
- `icon_a.png` ... `icon_z.png`

Android không cho resource có chữ hoa, nên dùng `icon_a`, `icon_b`, ... thay vì `icon_A`, `icon_B`.

## File chính

- `app/src/main/res/layout/activity_main.xml`
- `app/src/main/res/layout/item_app.xml`
- `app/src/main/java/com/example/touchapplauncher/MainActivity.kt`
- `app/src/main/java/com/example/touchapplauncher/data/AppEntity.kt`
- `app/src/main/java/com/example/touchapplauncher/data/AppDao.kt`
- `app/src/main/java/com/example/touchapplauncher/data/AppDatabase.kt`
- `app/src/main/java/com/example/touchapplauncher/data/AppRepository.kt`
- `app/src/main/java/com/example/touchapplauncher/ui/AppAdapter.kt`

## Cách chạy

1. Mở thư mục project bằng Android Studio.
2. Sync Gradle.
3. Chạy app trên máy thật hoặc emulator.
4. Khi app hỏi quyền Usage Access, bật nếu muốn sắp xếp theo thời gian dùng gần nhất của toàn hệ thống.

Nếu không bật Usage Access, app vẫn chạy offline; lúc đó `LastUseTime` sẽ được cập nhật theo những app được mở thông qua menu này.
