package main

import (
	"bytes"
	"crypto/sha256"
	_ "embed"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"time"
)

//go:embed profile.json
var versionData []byte

//go:embed Lumen.jar
var mod []byte

const profileID = "lumenvisuals12111"
const title = "Lumen 1.21.11"

type library struct{ Name, URL, SHA256 string }
type versionInfo struct {
	ID        string
	Libraries []library
}

var version versionInfo

func init() {
	if err := json.Unmarshal(versionData, &version); err != nil {
		panic(err)
	}
}
func game(root string) string { return filepath.Join(root, "lumen", "1.21.11") }
func jar(root string) string  { return filepath.Join(game(root), "mods", "Lumen-1.21.11.jar") }
func description(root string) string {
	return filepath.Join(root, "versions", version.ID, version.ID+".json")
}
func (l library) path() string {
	p := strings.Split(l.Name, ":")
	return strings.ReplaceAll(p[0], ".", "/") + "/" + p[1] + "/" + p[2] + "/" + p[1] + "-" + p[2] + ".jar"
}
func (l library) valid(b []byte) bool { return fmt.Sprintf("%x", sha256.Sum256(b)) == l.SHA256 }

type files map[string]json.RawMessage

func profilesPath(root string) string {
	// The current official launcher uses launcher_profiles.json. Some Store builds use the alternate file.
	p := filepath.Join(root, "launcher_profiles.json")
	if _, e := os.Stat(p); os.IsNotExist(e) {
		return filepath.Join(root, "launcher_profiles_microsoft_store.json")
	}
	return p
}
func readProfiles(root string) ([]byte, files, files, error) {
	b, e := os.ReadFile(profilesPath(root))
	if e != nil {
		return nil, nil, nil, errors.New("Откройте официальный Minecraft Launcher, войдите в аккаунт и запустите Java Edition 1.21.11. Затем полностью закройте игру и лаунчер.")
	}
	var config, profiles files
	if json.Unmarshal(b, &config) != nil || json.Unmarshal(config["profiles"], &profiles) != nil || profiles == nil {
		return nil, nil, nil, errors.New("Не удалось прочитать список профилей Minecraft. Файл не изменён.")
	}
	return b, config, profiles, nil
}
func ready(root string) bool {
	_, _, profiles, e := readProfiles(root)
	if e != nil {
		return false
	}
	var p struct{ GameDir, LastVersionID string }
	if json.Unmarshal(profiles[profileID], &p) != nil || p.LastVersionID != version.ID || p.GameDir != game(root) {
		return false
	}
	if b, _ := os.ReadFile(jar(root)); !bytes.Equal(b, mod) {
		return false
	}
	if b, _ := os.ReadFile(description(root)); !bytes.Equal(b, versionData) {
		return false
	}
	for _, l := range version.Libraries {
		b, _ := os.ReadFile(filepath.Join(root, "libraries", l.path()))
		if !l.valid(b) {
			return false
		}
	}
	return true
}
func atomicWrite(path string, b []byte) error {
	dir := filepath.Dir(path)
	if e := os.MkdirAll(dir, 0755); e != nil {
		return e
	}
	f, e := os.CreateTemp(dir, ".lumen-*")
	if e != nil {
		return e
	}
	defer os.Remove(f.Name())
	_, e = f.Write(b)
	if err := f.Close(); err != nil {
		return err
	}
	if e != nil {
		return e
	}
	return os.Rename(f.Name(), path)
}
func fetch(url string) ([]byte, error) {
	c := http.Client{Timeout: 35 * time.Second}
	resp, e := c.Get(url)
	if e != nil {
		return nil, e
	}
	defer resp.Body.Close()
	if resp.StatusCode != 200 {
		return nil, errors.New(resp.Status)
	}
	return io.ReadAll(io.LimitReader(resp.Body, 12<<20))
}
func install(root string, download func(string) ([]byte, error), progress func(int)) error {
	original, config, profiles, e := readProfiles(root)
	if e != nil {
		return e
	}
	for i, l := range version.Libraries {
		dest := filepath.Join(root, "libraries", l.path())
		data, e := os.ReadFile(dest)
		if os.IsNotExist(e) {
			data, e = download(l.URL + l.path())
			if e != nil {
				return fmt.Errorf("Ошибка загрузки Fabric. Проверьте подключение к интернету.\n%w", e)
			}
			if !l.valid(data) {
				return fmt.Errorf("Не совпадает SHA-256 для %s", l.Name)
			}
			if e = atomicWrite(dest, data); e != nil {
				return e
			}
		} else if e != nil {
			return e
		} else if !l.valid(data) {
			return fmt.Errorf("В папке уже есть библиотека с другой контрольной суммой. Файл сохранён без изменений.\n%s", dest)
		}
		progress((i + 1) * 90 / len(version.Libraries))
	}
	if e = atomicWrite(description(root), versionData); e != nil {
		return e
	}
	if e = atomicWrite(jar(root), mod); e != nil {
		return e
	}
	var profile files
	if raw, exists := profiles[profileID]; exists {
		if json.Unmarshal(raw, &profile) != nil || profile == nil {
			return errors.New("Ошибка профиля Lumen")
		}
	} else {
		now := time.Now().UTC().Format("2006-01-02T15:04:05.000Z")
		profile = files{}
		for k, v := range map[string]string{"created": now, "lastUsed": now, "name": title, "type": "custom", "icon": "Amethyst_Block"} {
			profile[k], _ = json.Marshal(v)
		}
	}
	profile["lastVersionId"], _ = json.Marshal(version.ID)
	profile["gameDir"], _ = json.Marshal(game(root))
	profiles[profileID], _ = json.Marshal(profile)
	config["profiles"], _ = json.Marshal(profiles)
	updated, e := json.MarshalIndent(config, "", "  ")
	if e != nil {
		return e
	}
	path := profilesPath(root)
	check, e := os.ReadFile(path)
	if e != nil || !bytes.Equal(original, check) {
		return errors.New("Профили изменились во время установки. Закройте Minecraft Launcher и повторите установку.")
	}
	backup := path + ".lumen.bak"
	if _, err := os.Stat(backup); os.IsNotExist(err) {
		if e = atomicWrite(backup, original); e != nil {
			return e
		}
	}
	if e = atomicWrite(path, updated); e != nil {
		return e
	}
	progress(100)
	return nil
}
