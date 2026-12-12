package main

import (
	"image/png"
	"os"
	"testing"
)

func TestUI(t *testing.T) {
	b := drawUI(state{}, 2)
	if b.Rect.Dx() != width*2 || b.RGBAAt(0, 0).A != 0 || b.RGBAAt(202, 400).G < 200 {
		t.Fatal("UI pixels")
	}
	if dst := os.Getenv("LUMEN_PREVIEW"); dst != "" {
		f, e := os.Create(dst)
		if e != nil {
			t.Fatal(e)
		}
		defer f.Close()
		if e = png.Encode(f, b); e != nil {
			t.Fatal(e)
		}
	}
}
