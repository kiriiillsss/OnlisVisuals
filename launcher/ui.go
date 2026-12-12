package main

import (
	_ "embed"
	"fmt"
	"github.com/fogleman/gg"
	"golang.org/x/image/font"
	"golang.org/x/image/font/opentype"
	"image"
	"math"
)

//go:embed Manrope.ttf
var typeface []byte

const (
	width  = 468
	height = 314
	mint   = "#61EBD1"
	white  = "#F4F7FB"
	dim    = "#A5AFBF"
	black  = "#101419"
)

type state struct {
	installed, busy bool
	hover, progress int
}
type area struct{ x, y, w, h int }

var zones = []area{{}, {404, 12, 48, 44}, {360, 12, 44, 44}, {24, 184, 360, 54}, {394, 184, 50, 54}, {24, 255, 420, 42}}

func target(x, y int) int {
	for i, r := range zones {
		if x >= r.x && y >= r.y && x < r.x+r.w && y < r.y+r.h {
			return i
		}
	}
	return 0
}

var faces = map[[2]int]font.Face{}
var family, parseError = opentype.Parse(typeface)

func drawUI(s state, scale float64) *image.RGBA {
	if parseError != nil {
		panic(parseError)
	}
	im := image.NewRGBA(image.Rect(0, 0, int(math.Round(width*scale)), int(math.Round(height*scale))))
	d := gg.NewContextForRGBA(im)
	d.Scale(scale, scale)
	rect := func(x, y, w, h, r float64, c string) {
		d.SetHexColor(c)
		d.DrawRoundedRectangle(x, y, w, h, r)
		d.Fill()
	}
	line := func(x, y, xx, yy, t float64, c string) {
		d.SetHexColor(c)
		d.SetLineWidth(t * scale)
		d.DrawLine(x, y, xx, yy)
		d.Stroke()
	}
	text := func(msg string, x, y float64, pt int, col string, center bool) {
		key := [2]int{pt, int(scale * 100)}
		if faces[key] == nil {
			faces[key], _ = opentype.NewFace(family, &opentype.FaceOptions{Size: float64(pt) * scale, DPI: 72, Hinting: font.HintingNone})
		}
		d.Push()
		d.Identity()
		d.SetFontFace(faces[key])
		d.SetHexColor(col)
		if center {
			w, _ := d.MeasureString(msg)
			x -= w / 2 / scale
		}
		d.DrawString(msg, x*scale, (y+float64(pt)*.35)*scale)
		d.Pop()
	}
	poly := func(c string, p ...float64) {
		d.SetHexColor(c)
		d.MoveTo(p[0], p[1])
		for i := 2; i < len(p); i += 2 {
			d.LineTo(p[i], p[i+1])
		}
		d.ClosePath()
		d.Fill()
	}
	rect(0, 0, width, height, 23, "#39414B")
	rect(1, 1, width-2, height-2, 22, "#111419")
	poly(mint, 35, 22, 44, 22, 36, 39, 53, 39, 49, 47, 23, 47)
	poly(mint, 49, 22, 57, 22, 51, 35, 43, 35)
	text("Lumen", 66, 34, 23, white, false)
	text("VISUALS", 148, 36, 11, dim, false)
	if s.hover == 1 {
		rect(410, 17, 36, 34, 10, "#563337")
	}
	if s.hover == 2 {
		rect(364, 17, 36, 34, 10, "#2D333C")
	}
	line(376, 35, 388, 35, 1.7, dim)
	line(423, 29, 433, 39, 1.7, white)
	line(423, 39, 433, 29, 1.7, white)
	rect(24, 73, 420, 94, 15, "#20252D")
	// Isometric line icon.
	poly("#294941", 47, 110, 66, 100, 85, 110, 85, 131, 66, 142, 47, 131)
	poly("#406C63", 47, 110, 66, 100, 85, 110, 66, 121)
	for _, p := range [][4]float64{{47, 110, 66, 100}, {66, 100, 85, 110}, {85, 110, 85, 131}, {85, 131, 66, 142}, {66, 142, 47, 131}, {47, 131, 47, 110}, {47, 110, 66, 121}, {66, 121, 85, 110}, {66, 121, 66, 142}, {56, 105, 75, 115}, {57, 116, 76, 105}} {
		line(p[0], p[1], p[2], p[3], 1.7, mint)
	}
	text("Minecraft Java", 105, 106, 19, white, false)
	text("1.21.11    /    Fabric 0.18.4", 105, 134, 14, dim, false)
	tag := "Установка"
	tagColor := dim
	bg := "#2C333E"
	if s.installed {
		tag = "Готово"
		tagColor = mint
		bg = "#233D3B"
	}
	if s.busy {
		tag = fmt.Sprintf("%d%%", s.progress)
	}
	rect(319, 106, 108, 28, 14, bg)
	rect(330, 117, 6, 6, 3, tagColor)
	text(tag, 379, 120, 13, tagColor, true)
	action := "Установить Lumen"
	if s.installed {
		action = "Открыть Minecraft Launcher"
	}
	if s.busy {
		action = "Устанавливаем Fabric…"
	}
	color := mint
	if s.hover == 3 {
		color = "#87F6DD"
	}
	if s.busy {
		color = "#5AA697"
	}
	rect(24, 184, 360, 54, 13, color)
	text(action, 192, 211, 17, black, true)
	line(343, 211, 358, 211, 2, black)
	line(351, 204, 358, 211, 2, black)
	line(351, 218, 358, 211, 2, black)
	color = "#252B34"
	if s.hover == 4 {
		color = "#394452"
	}
	rect(394, 184, 50, 54, 13, color)
	d.SetHexColor(white)
	d.SetLineWidth(1.7 * scale)
	d.MoveTo(409, 218)
	d.LineTo(409, 203)
	d.LineTo(416, 203)
	d.LineTo(419, 206)
	d.LineTo(429, 206)
	d.LineTo(429, 218)
	d.ClosePath()
	d.Stroke()
	line(410, 209, 428, 209, 1.5, white)
	rect(24, 265, 90, 25, 6, "#282F38")
	text("Right Shift", 69, 277, 13, white, true)
	text("Настройки HUD в игре", 125, 277, 14, dim, false)
	if s.hover == 5 {
		dimColor := mint
		text("Помощь", 413, 277, 14, dimColor, true)
	} else {
		text("Помощь", 413, 277, 14, dim, true)
	}
	return im
}
