package main

import (
	"bytes"
	"os"
	"path/filepath"
	"testing"
)

func TestInstaller(t *testing.T) {
	if version.ID == "" || len(version.Libraries) < 2 || len(mod) < 1000 {
		t.Fatal("missing payload")
	}
	root := t.TempDir()
	file := filepath.Join(root, "launcher_profiles.json")
	original := []byte(`{"profiles":{"normal":{"name":"keep"}},"settings":{"flag":true}}`)
	if err := os.WriteFile(file, original, 0600); err != nil {
		t.Fatal(err)
	}
	bad := func(string) ([]byte, error) { return []byte("bad jar"), nil }
	noop := func(int) {}
	if install(root, bad, noop) == nil || ready(root) {
		t.Fatal("corrupt payload accepted")
	}
	if current, _ := os.ReadFile(file); !bytes.Equal(current, original) {
		t.Fatal("profile changed on failure")
	}
	saved := version
	defer func() { version = saved }()
	version.Libraries = nil
	for i := 0; i < 2; i++ {
		if e := install(root, bad, noop); e != nil {
			t.Fatal(e)
		}
		if !ready(root) {
			t.Fatal("install did not validate")
		}
	}
	_, doc, p, e := readProfiles(root)
	if e != nil || len(p) != 2 || p["normal"] == nil || doc["settings"] == nil {
		t.Fatal("lost unrelated profile or settings")
	}
	if backup, _ := os.ReadFile(file + ".lumen.bak"); !bytes.Equal(backup, original) {
		t.Fatal("incorrect backup")
	}
	if err := os.WriteFile(file, []byte("invalid json"), 0600); err != nil {
		t.Fatal(err)
	}
	if install(root, bad, noop) == nil {
		t.Fatal("malformed file accepted")
	}
}
