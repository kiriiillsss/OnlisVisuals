package main

import (
	_ "embed"
	wv "github.com/jchv/go-webview2"
	"github.com/jchv/go-webview2/webviewloader"
	"golang.org/x/sys/windows"
	"net/url"
	"os"
	"path/filepath"
	"runtime"
	"unsafe"
)

//go:embed Artiks.html
var page []byte
var user32 = windows.NewLazySystemDLL("user32.dll")

func showError(s string) {
	message, _ := windows.UTF16PtrFromString(s)
	title, _ := windows.UTF16PtrFromString("Artiks Visuals")
	user32.NewProc("MessageBoxW").Call(0, uintptr(unsafe.Pointer(message)), uintptr(unsafe.Pointer(title)), 16)
}
func main() {
	runtime.LockOSThread()
	root, err := os.UserCacheDir()
	if err != nil {
		showError(err.Error())
		return
	}
	dir := filepath.Join(root, "Artiks Visuals")
	if err := os.MkdirAll(dir, 0700); err != nil {
		showError(err.Error())
		return
	}
	file := filepath.Join(dir, "Artiks.html")
	if err := os.WriteFile(file, page, 0600); err != nil {
		showError(err.Error())
		return
	}
	if ver, err := webviewloader.GetInstalledVersion(); err != nil || ver == "" {
		showError("Установите Microsoft Edge WebView2 Runtime или откройте в браузере файл " + file)
		return
	}
	user32.NewProc("SetProcessDPIAware").Call()
	metric := user32.NewProc("GetSystemMetrics")
	sw, _, _ := metric.Call(0)
	sh, _, _ := metric.Call(1)
	dpi := uintptr(96)
	if p := user32.NewProc("GetDpiForSystem"); p.Find() == nil {
		dpi, _, _ = p.Call()
	}
	width := min(1280*dpi/96, sw*95/100)
	height := min(820*dpi/96, sh*90/100)
	w := wv.NewWithOptions(wv.WebViewOptions{DataPath: filepath.Join(dir, "WebView"), AutoFocus: true, WindowOptions: wv.WindowOptions{Title: "Artiks Visuals", Center: true, Width: uint(width), Height: uint(height), IconId: 1}})
	if w == nil {
		showError("Не удалось создать окно. Откройте в браузере файл " + file)
		return
	}
	defer w.Destroy()
	dark := uint32(1)
	windows.NewLazySystemDLL("dwmapi.dll").NewProc("DwmSetWindowAttribute").Call(uintptr(w.Window()), 20, uintptr(unsafe.Pointer(&dark)), 4)
	w.SetSize(730, 540, wv.HintMin)
	target := url.URL{Scheme: "file", Path: "/" + filepath.ToSlash(file)}
	w.Navigate(target.String())
	w.Run()
}
