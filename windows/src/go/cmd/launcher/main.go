package main

import (
	"encoding/json"
	"io"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"

	"veloce-windows/shared"
)

type NativeManifest struct {
	Name              string   `json:"name"`
	Description       string   `json:"description"`
	Path              string   `json:"path"`
	Type              string   `json:"type"`
	AllowedExtensions []string `json:"allowed_extensions"`
}

func copyFile(src, dst string) error {
	if err := os.MkdirAll(filepath.Dir(dst), 0o755); err != nil {
		return err
	}
	in, err := os.Open(src)
	if err != nil {
		return err
	}
	defer in.Close()

	out, err := os.Create(dst)
	if err != nil {
		return err
	}
	defer out.Close()

	_, err = io.Copy(out, in)
	return err
}

func registerNativeMessagingHost(appDir, dataDir string) {
	hostName := "veloce-native-host"
	if runtime.GOOS == "windows" {
		hostName = "veloce-native-host.exe"
	}
	hostExe := filepath.Join(appDir, "bin", hostName)

	manifest := NativeManifest{
		Name:              "veloce_desktop",
		Description:       "Veloce Browser Native Layout, Translation & Cloud Sync Host",
		Path:              hostExe,
		Type:              "stdio",
		AllowedExtensions: []string{"veloce-desktop@veloce.browser"},
	}
	b, err := json.MarshalIndent(manifest, "", "  ")
	if err != nil {
		return
	}

	if runtime.GOOS == "windows" {
		manifestPath := filepath.Join(dataDir, "veloce_desktop.json")
		_ = os.WriteFile(manifestPath, b, 0o644)
		cmd := exec.Command(
			"reg.exe", "add",
			`HKCU\Software\Mozilla\NativeMessagingHosts\veloce_desktop`,
			"/ve", "/t", "REG_SZ", "/d", manifestPath, "/f",
		)
		hideWindow(cmd)
		_ = cmd.Run()
	} else {
		// Standard Mozilla Native Messaging Host path on Linux
		home, err := os.UserHomeDir()
		if err == nil {
			nmDir := filepath.Join(home, ".mozilla", "native-messaging-hosts")
			_ = os.MkdirAll(nmDir, 0o755)
			_ = os.WriteFile(filepath.Join(nmDir, "veloce_desktop.json"), b, 0o644)
		}
	}
}

func main() {
	exePath, err := os.Executable()
	if err != nil {
		os.Exit(1)
	}
	if resolved, err := filepath.EvalSymlinks(exePath); err == nil {
		exePath = resolved
	}
	appDir := filepath.Dir(exePath)
	dataDir := filepath.Join(appDir, "data")
	profileDir := filepath.Join(dataDir, "profile")
	statePath := filepath.Join(dataDir, "veloce-ui-state.json")

	_ = os.MkdirAll(profileDir, 0o755)

	// Load or initialize Veloce layout & theme state and apply to isolated Gecko profile
	uiState := shared.LoadUIState(statePath)
	_ = shared.SaveUIState(statePath, uiState)
	_ = shared.ApplyProfileFiles(profileDir, uiState)

	// Ensure built-in Veloce Desktop WebExtension (.xpi) is installed in the isolated profile
	bundledXpi := filepath.Join(appDir, "extension", "veloce-desktop@veloce.browser.xpi")
	targetXpi := filepath.Join(profileDir, "extensions", "veloce-desktop@veloce.browser.xpi")
	if _, err := os.Stat(bundledXpi); err == nil {
		_ = copyFile(bundledXpi, targetXpi)
	}

	// Register Native Messaging Host for live layout switching, translation, and Google Sync
	registerNativeMessagingHost(appDir, dataDir)

	// Launch bundled Mozilla Gecko runtime in isolated profile
	geckoBin := "firefox"
	remotingName := "veloce-browser"
	if runtime.GOOS == "windows" {
		geckoBin = "firefox.exe"
		remotingName = "VeloceBrowser"
	}
	geckoExe := filepath.Join(appDir, "runtime", geckoBin)
	args := []string{"-profile", profileDir, "-no-remote"}
	if len(os.Args) > 1 {
		args = append(args, os.Args[1:]...)
	}

	cmd := exec.Command(geckoExe, args...)
	cmd.Dir = filepath.Join(appDir, "runtime")
	cmd.Env = append(os.Environ(),
		"VELOCE_APP_DIR="+appDir,
		"MOZ_APP_REMOTINGNAME="+remotingName,
	)
	_ = cmd.Start()
}
