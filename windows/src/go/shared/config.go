package shared

import (
	"encoding/json"
	"fmt"
	"os"
	"path/filepath"
	"strings"
)

// Supported UI layouts for Veloce Browser Windows (all powered by Mozilla Gecko)
const (
	LayoutVerticalZen    = "vertical_zen"
	LayoutClassic        = "classic"
	LayoutBottomBar      = "bottom_bar"
	LayoutMinimalFloat   = "minimal_float"
	LayoutCompactOneLine = "compact_oneline"
)

// Supported color themes
const (
	ThemeVeloceDark  = "veloce_dark"
	ThemeVeloceLight = "veloce_light"
	ThemeOledBlack   = "oled_black"
	ThemeNordArctic  = "nord_arctic"
	ThemeCyberViolet = "cyber_violet"
)

type UIState struct {
	Layout        string `json:"layout"`
	Theme         string `json:"theme"`
	HttpsOnly     bool   `json:"httpsOnly"`
	StrictPrivacy bool   `json:"strictPrivacy"`
}

func DefaultUIState() UIState {
	return UIState{
		Layout:        LayoutVerticalZen,
		Theme:         ThemeVeloceDark,
		HttpsOnly:     true,
		StrictPrivacy: true,
	}
}

func ValidLayout(id string) string {
	switch id {
	case LayoutVerticalZen, LayoutClassic, LayoutBottomBar, LayoutMinimalFloat, LayoutCompactOneLine:
		return id
	default:
		return LayoutVerticalZen
	}
}

func ValidTheme(id string) string {
	switch id {
	case ThemeVeloceDark, ThemeVeloceLight, ThemeOledBlack, ThemeNordArctic, ThemeCyberViolet:
		return id
	default:
		return ThemeVeloceDark
	}
}

func LoadUIState(statePath string) UIState {
	raw, err := os.ReadFile(statePath)
	if err != nil {
		return DefaultUIState()
	}
	var st UIState
	if err := json.Unmarshal(raw, &st); err != nil {
		return DefaultUIState()
	}
	st.Layout = ValidLayout(st.Layout)
	st.Theme = ValidTheme(st.Theme)
	return st
}

func SaveUIState(statePath string, st UIState) error {
	st.Layout = ValidLayout(st.Layout)
	st.Theme = ValidTheme(st.Theme)
	if err := os.MkdirAll(filepath.Dir(statePath), 0o755); err != nil {
		return err
	}
	data, err := json.MarshalIndent(st, "", "  ")
	if err != nil {
		return err
	}
	return os.WriteFile(statePath, data, 0o644)
}

type ThemePalette struct {
	Bg          string
	Surface     string
	SurfaceAlt  string
	Text        string
	TextMuted   string
	Accent      string
	Border      string
	TabActive   string
	SchemeValue int // 0 = dark, 1 = light
}

func PaletteForTheme(theme string) ThemePalette {
	switch ValidTheme(theme) {
	case ThemeVeloceLight:
		return ThemePalette{
			Bg:          "#F8FAFC",
			Surface:     "#FFFFFF",
			SurfaceAlt:  "#E2E8F0",
			Text:        "#0F172A",
			TextMuted:   "#475569",
			Accent:      "#0284C7",
			Border:      "#CBD5E1",
			TabActive:   "#E0F2FE",
			SchemeValue: 1,
		}
	case ThemeOledBlack:
		return ThemePalette{
			Bg:          "#000000",
			Surface:     "#08080A",
			SurfaceAlt:  "#141418",
			Text:        "#F8FAFC",
			TextMuted:   "#94A3B8",
			Accent:      "#38BDF8",
			Border:      "#202028",
			TabActive:   "#0C2D48",
			SchemeValue: 0,
		}
	case ThemeNordArctic:
		return ThemePalette{
			Bg:          "#2E3440",
			Surface:     "#3B4252",
			SurfaceAlt:  "#434C5E",
			Text:        "#ECEFF4",
			TextMuted:   "#D8DEE9",
			Accent:      "#88C0D0",
			Border:      "#4C566A",
			TabActive:   "#4C566A",
			SchemeValue: 0,
		}
	case ThemeCyberViolet:
		return ThemePalette{
			Bg:          "#120C1F",
			Surface:     "#1A122B",
			SurfaceAlt:  "#2B1F44",
			Text:        "#F5F3FF",
			TextMuted:   "#C4B5FD",
			Accent:      "#C084FC",
			Border:      "#4C3A70",
			TabActive:   "#3B1D6B",
			SchemeValue: 0,
		}
	default: // veloce_dark
		return ThemePalette{
			Bg:          "#0B1120",
			Surface:     "#0F172A",
			SurfaceAlt:  "#1E293B",
			Text:        "#F1F5F9",
			TextMuted:   "#94A3B8",
			Accent:      "#38BDF8",
			Border:      "#334155",
			TabActive:   "#163A56",
			SchemeValue: 0,
		}
	}
}

// GenerateThemeCSS returns Gecko userChrome CSS variables for the selected color theme.
func GenerateThemeCSS(theme string) string {
	p := PaletteForTheme(theme)
	return fmt.Sprintf(`/* Veloce Browser Theme: %s */
:root {
  --veloce-bg: %s;
  --veloce-surface: %s;
  --veloce-surface-alt: %s;
  --veloce-text: %s;
  --veloce-text-muted: %s;
  --veloce-accent: %s;
  --veloce-border: %s;
  --veloce-tab-active: %s;

  --toolbar-bgcolor: var(--veloce-surface) !important;
  --toolbar-color: var(--veloce-text) !important;
  --lwt-accent-color: var(--veloce-bg) !important;
  --lwt-text-color: var(--veloce-text) !important;
  --toolbar-field-background-color: var(--veloce-surface-alt) !important;
  --toolbar-field-color: var(--veloce-text) !important;
  --toolbar-field-focus-background-color: var(--veloce-surface-alt) !important;
  --toolbar-field-focus-color: var(--veloce-text) !important;
  --toolbar-field-border-color: var(--veloce-border) !important;
  --toolbar-field-focus-border-color: var(--veloce-accent) !important;
  --tab-selected-bgcolor: var(--veloce-tab-active) !important;
  --tab-selected-textcolor: var(--veloce-text) !important;
  --chrome-content-separator-color: var(--veloce-border) !important;
  --sidebar-background-color: var(--veloce-bg) !important;
  --sidebar-text-color: var(--veloce-text) !important;
  --sidebar-border-color: var(--veloce-border) !important;
}

#navigator-toolbox,
#TabsToolbar,
#nav-bar,
#PersonalToolbar,
#sidebar-main,
#sidebar-box {
  background-color: var(--veloce-surface) !important;
  color: var(--veloce-text) !important;
}

#urlbar-background {
  background-color: var(--veloce-surface-alt) !important;
  border-radius: 14px !important;
  border: 1px solid var(--veloce-border) !important;
}

#urlbar[focused="true"] > #urlbar-background {
  border-color: var(--veloce-accent) !important;
  box-shadow: 0 0 0 2px color-mix(in srgb, var(--veloce-accent) 28%%, transparent) !important;
}

.tab-background {
  border-radius: 10px !important;
  margin-block: 3px !important;
}

.tab-background[selected="true"] {
  background: var(--veloce-tab-active) !important;
  box-shadow: inset 0 0 0 1px color-mix(in srgb, var(--veloce-accent) 45%%, transparent) !important;
}
`, ValidTheme(theme), p.Bg, p.Surface, p.SurfaceAlt, p.Text, p.TextMuted, p.Accent, p.Border, p.TabActive)
}

// GenerateLayoutCSS produces the Gecko userChrome layout rules for any of the 5 Veloce layouts.
func GenerateLayoutCSS(layout string) string {
	switch ValidLayout(layout) {
	case LayoutVerticalZen:
		return `/* Veloce Layout: Vertical / Zen (Arc & Zen inspired vertical sidebar) */
#sidebar-main {
  background: var(--veloce-bg) !important;
  border-inline-end: 1px solid var(--veloce-border) !important;
  padding: 6px !important;
}
#nav-bar {
  padding-block: 4px !important;
  padding-inline: 10px !important;
  border-bottom: 1px solid var(--veloce-border) !important;
}
#urlbar-container {
  max-width: 780px !important;
  margin-inline: auto !important;
}
#tabbrowser-tabs[orient="vertical"] .tab-background {
  border-radius: 12px !important;
  margin-inline: 4px !important;
}
`
	case LayoutBottomBar:
		return `/* Veloce Layout: Barra Inferior (Estilo Veloce Android) */
#main-window,
body {
  display: flex !important;
  flex-direction: column !important;
}
#browser {
  order: 1 !important;
  flex: 1 1 auto !important;
}
#navigator-toolbox {
  order: 2 !important;
  border-top: 1px solid var(--veloce-border) !important;
  border-bottom: none !important;
  padding-bottom: 4px !important;
}
#nav-bar {
  order: 1 !important;
  padding-block: 4px !important;
}
#TabsToolbar {
  order: 2 !important;
  padding-inline: 8px !important;
}
#urlbar[open] {
  top: auto !important;
  bottom: 4px !important;
}
`
	case LayoutMinimalFloat:
		return `/* Veloce Layout: Minimalista / Flotante (auto-ocultable) */
#navigator-toolbox {
  position: relative !important;
  z-index: 100 !important;
  max-height: 8px !important;
  min-height: 8px !important;
  overflow: hidden !important;
  opacity: 0.18 !important;
  transition: max-height 180ms ease, opacity 160ms ease !important;
  border-bottom: 2px solid var(--veloce-accent) !important;
}
#navigator-toolbox:hover,
#navigator-toolbox:focus-within {
  max-height: 140px !important;
  overflow: visible !important;
  opacity: 1 !important;
  border-bottom: 1px solid var(--veloce-border) !important;
}
#urlbar-container {
  max-width: 720px !important;
  margin-inline: auto !important;
}
`
	case LayoutCompactOneLine:
		return `/* Veloce Layout: Compacto en Una Sola Línea */
#navigator-toolbox {
  display: flex !important;
  flex-direction: row !important;
  flex-wrap: nowrap !important;
  align-items: center !important;
  padding-inline: 6px !important;
  border-bottom: 1px solid var(--veloce-border) !important;
}
#nav-bar {
  order: 1 !important;
  flex: 0 1 420px !important;
  min-width: 280px !important;
  border: none !important;
  background: transparent !important;
}
#TabsToolbar {
  order: 2 !important;
  flex: 1 1 auto !important;
  min-width: 200px !important;
  background: transparent !important;
}
#PersonalToolbar {
  display: none !important;
}
.titlebar-spacer {
  display: none !important;
}
`
	default: // classic
		return `/* Veloce Layout: Clásico (pestañas arriba + barra moderna) */
#TabsToolbar {
  padding-top: 4px !important;
  padding-inline: 8px !important;
}
#nav-bar {
  padding-block: 4px !important;
  padding-inline: 10px !important;
  border-bottom: 1px solid var(--veloce-border) !important;
}
#urlbar-container {
  max-width: 820px !important;
  margin-inline: auto !important;
}
`
	}
}

// GenerateUserJS creates hardened privacy + Veloce layout prefs for the isolated Gecko profile.
func GenerateUserJS(st UIState) string {
	verticalTabs := ValidLayout(st.Layout) == LayoutVerticalZen
	palette := PaletteForTheme(st.Theme)

	var sb strings.Builder
	sb.WriteString("// Veloce Browser for Windows — Auto-generated Gecko preferences\n")
	sb.WriteString("user_pref(\"toolkit.legacyUserProfileCustomizations.stylesheets\", true);\n")
	sb.WriteString("user_pref(\"xpinstall.signatures.required\", false);\n")
	sb.WriteString("user_pref(\"extensions.autoDisableScopes\", 0);\n")
	sb.WriteString("user_pref(\"extensions.enabledScopes\", 15);\n")
	sb.WriteString("user_pref(\"browser.shell.checkDefaultBrowser\", false);\n")
	sb.WriteString("user_pref(\"browser.aboutwelcome.enabled\", false);\n")
	sb.WriteString("user_pref(\"trailhead.firstrun.didSeeAboutWelcome\", true);\n")
	sb.WriteString("user_pref(\"browser.startup.homepage_override.mstone\", \"ignore\");\n")
	sb.WriteString("user_pref(\"datareporting.healthreport.uploadEnabled\", false);\n")
	sb.WriteString("user_pref(\"datareporting.policy.dataSubmissionEnabled\", false);\n")
	sb.WriteString("user_pref(\"toolkit.telemetry.enabled\", false);\n")
	sb.WriteString("user_pref(\"toolkit.telemetry.unified\", false);\n")
	sb.WriteString("user_pref(\"extensions.pocket.enabled\", false);\n")
	sb.WriteString("user_pref(\"browser.newtabpage.activity-stream.feeds.topsites\", false);\n")
	sb.WriteString("user_pref(\"browser.newtabpage.activity-stream.showSponsored\", false);\n")
	sb.WriteString("user_pref(\"browser.newtabpage.activity-stream.showSponsoredTopSites\", false);\n")
	sb.WriteString("user_pref(\"media.videocontrols.picture-in-picture.video-toggle.enabled\", true);\n")
	sb.WriteString("user_pref(\"dom.disable_open_during_load\", true);\n")
	sb.WriteString(fmt.Sprintf("user_pref(\"layout.css.prefers-color-scheme.content-override\", %d);\n", palette.SchemeValue))
	sb.WriteString(fmt.Sprintf("user_pref(\"sidebar.revamp\", %t);\n", verticalTabs))
	sb.WriteString(fmt.Sprintf("user_pref(\"sidebar.verticalTabs\", %t);\n", verticalTabs))
	sb.WriteString(fmt.Sprintf("user_pref(\"dom.security.https_only_mode\", %t);\n", st.HttpsOnly))
	if st.StrictPrivacy {
		sb.WriteString("user_pref(\"browser.contentblocking.category\", \"strict\");\n")
		sb.WriteString("user_pref(\"privacy.trackingprotection.enabled\", true);\n")
		sb.WriteString("user_pref(\"privacy.trackingprotection.socialtracking.enabled\", true);\n")
		sb.WriteString("user_pref(\"privacy.trackingprotection.cryptomining.enabled\", true);\n")
		sb.WriteString("user_pref(\"privacy.trackingprotection.fingerprinting.enabled\", true);\n")
		sb.WriteString("user_pref(\"privacy.globalprivacycontrol.enabled\", true);\n")
		sb.WriteString("user_pref(\"network.trr.mode\", 2);\n")
	} else {
		sb.WriteString("user_pref(\"browser.contentblocking.category\", \"standard\");\n")
	}
	return sb.String()
}

// ApplyProfileFiles writes user.js and chrome/*.css into the isolated Gecko profile directory.
func ApplyProfileFiles(profileDir string, st UIState) error {
	chromeDir := filepath.Join(profileDir, "chrome")
	if err := os.MkdirAll(chromeDir, 0o755); err != nil {
		return err
	}
	if err := os.WriteFile(filepath.Join(profileDir, "user.js"), []byte(GenerateUserJS(st)), 0o644); err != nil {
		return err
	}
	if err := os.WriteFile(filepath.Join(chromeDir, "veloce-theme.css"), []byte(GenerateThemeCSS(st.Theme)), 0o644); err != nil {
		return err
	}
	if err := os.WriteFile(filepath.Join(chromeDir, "veloce-layout.css"), []byte(GenerateLayoutCSS(st.Layout)), 0o644); err != nil {
		return err
	}
	userChrome := `@import url("veloce-theme.css");
@import url("veloce-layout.css");

/* Hide default Firefox account & sync promo chrome in favor of Veloce Sync */
#fxa-toolbar-menu-button {
  display: none !important;
}
`
	if err := os.WriteFile(filepath.Join(chromeDir, "userChrome.css"), []byte(userChrome), 0o644); err != nil {
		return err
	}
	userContent := `/* Veloce subtle dark scrollbars */
:root {
  scrollbar-width: thin;
}
`
	return os.WriteFile(filepath.Join(chromeDir, "userContent.css"), []byte(userContent), 0o644)
}
