package shared

import (
	"os"
	"path/filepath"
	"strings"
	"testing"
)

func TestAllFiveLayoutsGenerateDistinctCSS(t *testing.T) {
	layouts := []string{
		LayoutVerticalZen,
		LayoutClassic,
		LayoutBottomBar,
		LayoutMinimalFloat,
		LayoutCompactOneLine,
	}
	seen := map[string]bool{}
	for _, l := range layouts {
		css := GenerateLayoutCSS(l)
		if len(css) < 60 {
			t.Fatalf("layout %s produced unexpectedly short CSS", l)
		}
		if seen[css] {
			t.Fatalf("layout %s duplicated another layout CSS", l)
		}
		seen[css] = true
	}
}

func TestUserJSTogglesVerticalTabsAndPrivacy(t *testing.T) {
	zen := GenerateUserJS(UIState{Layout: LayoutVerticalZen, Theme: ThemeVeloceDark, HttpsOnly: true, StrictPrivacy: true})
	if !strings.Contains(zen, `user_pref("sidebar.verticalTabs", true);`) {
		t.Fatalf("expected verticalTabs=true for vertical_zen layout")
	}
	if !strings.Contains(zen, `user_pref("dom.security.https_only_mode", true);`) {
		t.Fatalf("expected https_only_mode=true")
	}

	classic := GenerateUserJS(UIState{Layout: LayoutClassic, Theme: ThemeVeloceLight, HttpsOnly: false, StrictPrivacy: true})
	if !strings.Contains(classic, `user_pref("sidebar.verticalTabs", false);`) {
		t.Fatalf("expected verticalTabs=false for classic layout")
	}
	if !strings.Contains(classic, `user_pref("layout.css.prefers-color-scheme.content-override", 1);`) {
		t.Fatalf("expected light color scheme override for veloce_light theme")
	}
}

func TestApplyProfileFilesWritesAllChromeFiles(t *testing.T) {
	tmp := t.TempDir()
	st := UIState{Layout: LayoutBottomBar, Theme: ThemeCyberViolet, HttpsOnly: true, StrictPrivacy: true}
	if err := ApplyProfileFiles(tmp, st); err != nil {
		t.Fatalf("ApplyProfileFiles failed: %v", err)
	}
	for _, rel := range []string{
		"user.js",
		"chrome/userChrome.css",
		"chrome/userContent.css",
		"chrome/veloce-layout.css",
		"chrome/veloce-theme.css",
	} {
		if _, err := os.Stat(filepath.Join(tmp, rel)); err != nil {
			t.Fatalf("missing generated file %s: %v", rel, err)
		}
	}
}
