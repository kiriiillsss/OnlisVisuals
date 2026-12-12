package main

import (
	"fmt"
	"golang.org/x/sys/windows"
	"math"
	"os"
	"path/filepath"
	"runtime"
	"syscall"
	"unsafe"
)

var (
	user  = windows.NewLazySystemDLL("user32.dll")
	gdi   = windows.NewLazySystemDLL("gdi32.dll")
	shell = windows.NewLazySystemDLL("shell32.dll")
	model state
	scale = 1.0
	root  string
	done  = make(chan error, 1)
)

type point struct{ X, Y int32 }
type message struct {
	window  uintptr
	id      uint32
	wp, lp  uintptr
	time    uint32
	pt      point
	private uint32
}
type class struct {
	size, style                        uint32
	proc                               uintptr
	extra, windowExtra                 int32
	instance, icon, cursor, background uintptr
	menu, name                         *uint16
	smallIcon                          uintptr
}
type bitmap struct {
	size                   uint32
	w, h                   int32
	planes, bits           uint16
	compression, imageSize uint32
	xp, yp                 int32
	colors, important      uint32
}

func ptr[T any](p *T) uintptr { return uintptr(unsafe.Pointer(p)) }
func utf(s string) *uint16    { p, _ := windows.UTF16PtrFromString(s); return p }
func call(name string, args ...uintptr) uintptr {
	r, _, _ := user.NewProc(name).Call(args...)
	return r
}
func dc(name string, args ...uintptr) uintptr { r, _, _ := gdi.NewProc(name).Call(args...); return r }
func alert(h uintptr, msg string, style uintptr) uintptr {
	t, c := utf(msg), utf("Lumen Visuals")
	r := call("MessageBoxW", h, ptr(t), ptr(c), style)
	runtime.KeepAlive(t)
	runtime.KeepAlive(c)
	return r
}
func paint(hwnd uintptr) {
	im := drawUI(model, scale)
	w, h := int32(im.Bounds().Dx()), int32(im.Bounds().Dy())
	screen := call("GetDC", 0)
	defer call("ReleaseDC", 0, screen)
	mem := dc("CreateCompatibleDC", screen)
	defer dc("DeleteDC", mem)
	info := &bitmap{size: 40, w: w, h: -h, planes: 1, bits: 32}
	var pixels unsafe.Pointer
	dib := dc("CreateDIBSection", mem, ptr(info), 0, ptr(&pixels), 0, 0)
	if dib == 0 {
		return
	}
	defer dc("DeleteObject", dib)
	out := unsafe.Slice((*byte)(pixels), len(im.Pix))
	for i := 0; i < len(out); i += 4 {
		out[i], out[i+1], out[i+2], out[i+3] = im.Pix[i+2], im.Pix[i+1], im.Pix[i], im.Pix[i+3]
	}
	old := dc("SelectObject", mem, dib)
	blend := uint32(0x01ff0000)
	size, origin := point{w, h}, point{}
	call("UpdateLayeredWindow", hwnd, screen, 0, ptr(&size), mem, ptr(&origin), 0, ptr(&blend), 2)
	dc("SelectObject", mem, old)
}
func openPath(h uintptr, path string) bool {
	verb, target := utf("open"), utf(path)
	result, _, _ := shell.NewProc("ShellExecuteW").Call(h, ptr(verb), ptr(target), 0, 0, 1)
	runtime.KeepAlive(verb)
	runtime.KeepAlive(target)
	return result > 32
}
func launch(h uintptr) {
	for _, key := range []string{"ProgramFiles(x86)", "ProgramFiles", "LOCALAPPDATA"} {
		base := os.Getenv(key)
		if !filepath.IsAbs(base) {
			continue
		}
		path := filepath.Join(base, "Minecraft Launcher", "MinecraftLauncher.exe")
		if _, e := os.Stat(path); e == nil && openPath(h, path) {
			return
		}
	}
	if !openPath(h, `shell:AppsFolder\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft`) {
		alert(h, "Откройте Minecraft Launcher из меню «Пуск». В разделе Java Edition выберите «Lumen 1.21.11» и нажмите «Играть».", 64)
	}
}
func action(h uintptr, n int) {
	switch n {
	case 1:
		call("SendMessageW", h, 0x10, 0, 0)
	case 2:
		call("ShowWindow", h, 6)
	case 3:
		if model.busy {
			return
		}
		if model.installed {
			launch(h)
			return
		}
		if _, _, _, e := readProfiles(root); e != nil {
			alert(h, e.Error(), 48)
			return
		}
		if alert(h, "Полностью закройте Minecraft и Minecraft Launcher.\n\nДобавить отдельный профиль «Lumen 1.21.11»? Библиотеки Fabric будут загружены с maven.fabricmc.net, а копия списка профилей сохранится рядом с оригиналом.", 0x24) != 6 {
			return
		}
		model.busy = true
		model.progress = 0
		paint(h)
		go func() {
			done <- install(root, fetch, func(p int) { call("PostMessageW", h, 0x8001, uintptr(p), 0) })
			call("PostMessageW", h, 0x8002, 0, 0)
		}()
	case 4:
		path := game(root)
		if _, e := os.Stat(path); e != nil {
			path = root
		}
		if !openPath(h, path) {
			alert(h, "Папка Minecraft не найдена. Сначала запустите Java Edition через официальный лаунчер.", 48)
		}
	case 5:
		alert(h, "1. Запустите Minecraft Java 1.21.11 один раз. Закройте игру и официальный лаунчер.\n2. Установите Lumen и откройте Minecraft Launcher.\n3. Выберите профиль «Lumen 1.21.11» и нажмите «Играть». Если он скрыт, включите показ модифицированных установок.\n4. В мире нажмите правый Shift. Esc закрывает меню.\n\nПапка профиля\n"+game(root), 64)
	}
}
func windowProc(h, id, w, l uintptr) uintptr {
	switch id {
	case 0x10:
		if !model.busy {
			call("DestroyWindow", h)
		}
		return 0
	case 2:
		call("PostQuitMessage", 0)
		return 0
	case 0x8001:
		model.progress = int(w)
		paint(h)
		return 0
	case 0x8002:
		e := <-done
		model.busy = false
		model.installed = e == nil && ready(root)
		paint(h)
		if e != nil {
			alert(h, e.Error(), 48)
		} else if model.installed {
			alert(h, "Готово! Откройте Minecraft Launcher, выберите «Lumen 1.21.11» и нажмите «Играть».\n\nВ мире нажмите правый Shift для настройки HUD.", 64)
		} else {
			alert(h, "Не удалось проверить установку. Закройте Minecraft Launcher и повторите попытку.", 48)
		}
		return 0
	case 0x100:
		if w == 27 {
			action(h, 1)
		} else if w == 13 {
			action(h, 3)
		} else if w == 112 {
			action(h, 5)
		}
		return 0
	case 0x200, 0x201:
		x, y := int(float64(int16(l))/scale), int(float64(int16(l>>16))/scale)
		n := target(x, y)
		if id == 0x201 {
			if n != 0 {
				action(h, n)
			} else if y < 70 {
				call("ReleaseCapture")
				call("SendMessageW", h, 0xa1, 2, 0)
			}
		} else {
			if n != model.hover {
				model.hover = n
				paint(h)
			}
			cursor := uintptr(32512)
			if n != 0 {
				cursor = 32649
			}
			call("SetCursor", call("LoadCursorW", 0, cursor))
		}
		return 0
	}
	return call("DefWindowProcW", h, id, w, l)
}
func main() {
	runtime.LockOSThread()
	call("SetProcessDPIAware")
	folder, e := os.UserConfigDir()
	if e != nil || !filepath.IsAbs(folder) {
		alert(0, "Не найдена папка AppData.", 48)
		return
	}
	root = filepath.Join(folder, ".minecraft")
	model.installed = ready(root)
	display := call("GetDC", 0)
	scale = math.Max(1, math.Min(3, float64(dc("GetDeviceCaps", display, 88))/96))
	call("ReleaseDC", 0, display)
	sw, sh := int(call("GetSystemMetrics", 0)), int(call("GetSystemMetrics", 1))
	scale = math.Min(scale, math.Min(float64(sw-20)/width, float64(sh-48)/height))
	w, h := int(math.Round(width*scale)), int(math.Round(height*scale))
	instance, _, _ := windows.NewLazySystemDLL("kernel32.dll").NewProc("GetModuleHandleW").Call(0)
	name := utf("Lumen Visuals")
	wc := class{proc: syscall.NewCallback(windowProc), instance: instance, name: name, cursor: call("LoadCursorW", 0, 32512)}
	wc.size = uint32(unsafe.Sizeof(wc))
	if call("RegisterClassExW", ptr(&wc)) == 0 {
		alert(0, "Не удалось создать класс окна.", 16)
		return
	}
	hwnd := call("CreateWindowExW", 0x80000|0x40000, ptr(name), ptr(name), 0x80000000|0x20000|0x80000, uintptr((sw-w)/2), uintptr((sh-h)/2), uintptr(w), uintptr(h), 0, 0, instance, 0)
	runtime.KeepAlive(wc)
	if hwnd == 0 {
		alert(0, fmt.Sprint("Не удалось открыть окно Lumen."), 16)
		return
	}
	paint(hwnd)
	call("ShowWindow", hwnd, 5)
	var msg message
	for int32(call("GetMessageW", ptr(&msg), 0, 0, 0)) > 0 {
		call("TranslateMessage", ptr(&msg))
		call("DispatchMessageW", ptr(&msg))
	}
}
