# Artiks Visuals

Интерактивный макет лаунчера для Minecraft Java Edition. Интерфейс работает локально. Кнопка «Запустить» показывает параметры выбранной версии. Игра и авторизация не подключены.

[Скачать для Windows x64](https://github.com/kiriiillsss/OnlisVisuals/raw/refs/heads/artiks-visuals/Artiks-Visuals.exe) · [Скачать HTML](https://github.com/kiriiillsss/OnlisVisuals/raw/refs/heads/artiks-visuals/Artiks.html) · [Сверить SHA-256](SHA256SUMS.txt)

![Главный экран Artiks Visuals](preview.jpg)

## Как открыть

Для Windows 10 или 11 x64 скачайте и откройте **Artiks-Visuals.exe**. Требуется [Microsoft Edge WebView2 Runtime](https://developer.microsoft.com/microsoft-edge/webview2/). Файл без цифровой подписи. Если Windows выводит предупреждение, можно воспользоваться браузерной версией.

Для браузера сохраните **Artiks.html** и откройте его в актуальном Edge, Chrome или Firefox. Иллюстрации и шрифты встроены. Соединение с интернетом для просмотра не требуется.

## Что попробовать

- Нажмите на блок рядом с «Запустить» и выберите одну из семи версий.
- Откройте профиль в правом верхнем углу, смените ник и аватар.
- Перелистните панорамы стрелками или откройте настройки. В настройках также можно поменять демонстрационные параметры игры.
- Нажмите на новость, чтобы прочитать её. Из статей «Сакура» и «Северное сияние» можно установить фон.
- Добавьте друга по нику и откройте диалог. Новости, друзья и статусы служат примерами. Сообщения сохраняются только локально.

Приложение хранит файлы в папке `%LOCALAPPDATA%\Artiks Visuals`. У браузерной версии отдельное хранилище в профиле браузера.

## Сборка

Для сборки Windows-оболочки понадобится Go 1.25.5 или новее. Из корня этой ветки выполните в PowerShell следующие команды.

```powershell
Copy-Item .\Artiks.html .\source\Artiks.html
Set-Location .\source
go run github.com/akavel/rsrc@v0.10.2 -ico artiks.ico -o icon.syso
$env:GOARCH = "amd64"
go build -buildvcs=false -trimpath -ldflags="-H windowsgui" -o ..\Artiks-Visuals.exe .
```

[Сторонние компоненты и лицензии](THIRD_PARTY.txt)

Неофициальный проект. Он не связан с Mojang или Microsoft и не одобрен ими.
