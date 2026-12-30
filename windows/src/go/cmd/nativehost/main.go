package main

import (
	"bufio"
	"encoding/binary"
	"encoding/json"
	"fmt"
	"io"
	"net"
	"net/http"
	"net/url"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"

	"veloce-windows/shared"
)

type IncomingMessage struct {
	ID            string          `json:"id"`
	Action        string          `json:"action"`
	Layout        string          `json:"layout,omitempty"`
	Theme         string          `json:"theme,omitempty"`
	HttpsOnly     *bool           `json:"httpsOnly,omitempty"`
	StrictPrivacy *bool           `json:"strictPrivacy,omitempty"`
	TargetLang    string          `json:"targetLang,omitempty"`
	Segments      []TextSegment   `json:"segments,omitempty"`
	URL           string          `json:"url,omitempty"`
	Snapshot      json.RawMessage `json:"snapshot,omitempty"`
}

type TextSegment struct {
	ID   int    `json:"id"`
	Text string `json:"text"`
}

type OutgoingMessage struct {
	ID          string          `json:"id,omitempty"`
	Type        string          `json:"type,omitempty"`
	OK          bool            `json:"ok"`
	Error       string          `json:"error,omitempty"`
	State       *shared.UIState `json:"state,omitempty"`
	URL         string          `json:"url,omitempty"`
	Text        string          `json:"text,omitempty"`
	Segments    []TextSegment   `json:"segments,omitempty"`
	MergedData  json.RawMessage `json:"mergedData,omitempty"`
	Version     string          `json:"version,omitempty"`
}

var (
	stdoutMu        sync.Mutex
	snapshotMu      sync.RWMutex
	localSnapshot   json.RawMessage = json.RawMessage(`{}`)
	syncServerOnce  sync.Once
	syncServerPort  int
	syncServerErr   error
)

func sendMessage(msg OutgoingMessage) {
	data, err := json.Marshal(msg)
	if err != nil {
		return
	}
	stdoutMu.Lock()
	defer stdoutMu.Unlock()
	var lenBuf [4]byte
	binary.LittleEndian.PutUint32(lenBuf[:], uint32(len(data)))
	_, _ = os.Stdout.Write(lenBuf[:])
	_, _ = os.Stdout.Write(data)
}

func readMessage(r io.Reader) ([]byte, error) {
	var lenBuf [4]byte
	if _, err := io.ReadFull(r, lenBuf[:]); err != nil {
		return nil, err
	}
	length := binary.LittleEndian.Uint32(lenBuf[:])
	if length == 0 || length > 8*1024*1024 {
		return nil, fmt.Errorf("invalid message length %d", length)
	}
	buf := make([]byte, length)
	if _, err := io.ReadFull(r, buf); err != nil {
		return nil, err
	}
	return buf, nil
}

func resolveAppDir() string {
	if envDir := os.Getenv("VELOCE_APP_DIR"); envDir != "" {
		return envDir
	}
	exe, err := os.Executable()
	if err != nil {
		return "."
	}
	// Host sits inside <AppDir>/bin/veloce-native-host.exe
	return filepath.Dir(filepath.Dir(exe))
}

func ensureSyncServer(appDir string) (int, error) {
	syncServerOnce.Do(func() {
		syncDir := filepath.Join(appDir, "sync")
		mux := http.NewServeMux()

		mux.Handle("/", http.FileServer(http.Dir(syncDir)))

		mux.HandleFunc("/api/snapshot", func(w http.ResponseWriter, r *http.Request) {
			w.Header().Set("Content-Type", "application/json")
			w.Header().Set("Cache-Control", "no-store")
			snapshotMu.RLock()
			defer snapshotMu.RUnlock()
			_, _ = w.Write(localSnapshot)
		})

		mux.HandleFunc("/api/merged", func(w http.ResponseWriter, r *http.Request) {
			if r.Method != http.MethodPost {
				http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
				return
			}
			body, err := io.ReadAll(io.LimitReader(r.Body, 4*1024*1024))
			if err != nil || !json.Valid(body) {
				http.Error(w, "invalid json", http.StatusBadRequest)
				return
			}
			sendMessage(OutgoingMessage{
				Type:       "syncMerged",
				OK:         true,
				MergedData: json.RawMessage(body),
			})
			w.Header().Set("Content-Type", "application/json")
			_, _ = w.Write([]byte(`{"ok":true}`))
		})

		// Prefer fixed loopback port 48731, fallback to any free local port
		ln, err := net.Listen("tcp", "127.0.0.1:48731")
		if err != nil {
			ln, err = net.Listen("tcp", "127.0.0.1:0")
		}
		if err != nil {
			syncServerErr = err
			return
		}
		syncServerPort = ln.Addr().(*net.TCPAddr).Port
		srv := &http.Server{Handler: mux}
		go func() {
			_ = srv.Serve(ln)
		}()
	})
	return syncServerPort, syncServerErr
}

func translateSegments(segments []TextSegment, targetLang string) []TextSegment {
	if len(segments) == 0 {
		return nil
	}
	client := &http.Client{Timeout: 12 * time.Second}
	const delim = "\n§§§\n"
	const maxChars = 1400

	var batches [][]TextSegment
	var cur []TextSegment
	curLen := 0
	for _, s := range segments {
		if len(cur) > 0 && curLen+len(s.Text)+len(delim) > maxChars {
			batches = append(batches, cur)
			cur = nil
			curLen = 0
		}
		cur = append(cur, s)
		curLen += len(s.Text) + len(delim)
	}
	if len(cur) > 0 {
		batches = append(batches, cur)
	}

	var out []TextSegment
	for _, batch := range batches {
		parts := make([]string, len(batch))
		for i, s := range batch {
			parts[i] = s.Text
		}
		joined := strings.Join(parts, delim)
		translated := translateBlock(client, joined, targetLang)
		if translated == "" {
			continue
		}
		split := strings.Split(translated, "§§§")
		if len(split) == len(batch) {
			for i, s := range batch {
				out = append(out, TextSegment{ID: s.ID, Text: strings.TrimSpace(split[i])})
			}
		} else {
			for _, s := range batch {
				single := translateBlock(client, s.Text, targetLang)
				if single != "" {
					out = append(out, TextSegment{ID: s.ID, Text: strings.TrimSpace(single)})
				}
			}
		}
	}
	return out
}

func translateBlock(client *http.Client, text, targetLang string) string {
	endpoint := "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=" +
		url.QueryEscape(targetLang) + "&dt=t&q=" + url.QueryEscape(text)
	req, err := http.NewRequest(http.MethodGet, endpoint, nil)
	if err != nil {
		return ""
	}
	req.Header.Set("User-Agent", "Mozilla/5.0")
	resp, err := client.Do(req)
	if err != nil {
		return ""
	}
	defer resp.Body.Close()
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		return ""
	}
	body, err := io.ReadAll(io.LimitReader(resp.Body, 1024*1024))
	if err != nil {
		return ""
	}
	var root []any
	if err := json.Unmarshal(body, &root); err != nil || len(root) == 0 {
		return ""
	}
	sentences, ok := root[0].([]any)
	if !ok {
		return ""
	}
	var sb strings.Builder
	for _, item := range sentences {
		arr, ok := item.([]any)
		if ok && len(arr) > 0 {
			if piece, ok := arr[0].(string); ok {
				sb.WriteString(piece)
			}
		}
	}
	return sb.String()
}

func fetchRemoteFilterList(rawURL string) (string, error) {
	parsed, err := url.Parse(strings.TrimSpace(rawURL))
	if err != nil || (parsed.Scheme != "https" && parsed.Scheme != "http") {
		return "", fmt.Errorf("URL inválida")
	}
	client := &http.Client{Timeout: 12 * time.Second}
	req, err := http.NewRequest(http.MethodGet, parsed.String(), nil)
	if err != nil {
		return "", err
	}
	req.Header.Set("User-Agent", "VeloceBrowser/1.1")
	resp, err := client.Do(req)
	if err != nil {
		return "", err
	}
	defer resp.Body.Close()
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		return "", fmt.Errorf("HTTP %d", resp.StatusCode)
	}
	scanner := bufio.NewScanner(resp.Body)
	var sb strings.Builder
	lines := 0
	for scanner.Scan() && lines < 3000 {
		sb.WriteString(scanner.Text())
		sb.WriteByte('\n')
		lines++
	}
	return sb.String(), nil
}

func main() {
	appDir := resolveAppDir()
	dataDir := filepath.Join(appDir, "data")
	profileDir := filepath.Join(dataDir, "profile")
	statePath := filepath.Join(dataDir, "veloce-ui-state.json")

	for {
		raw, err := readMessage(os.Stdin)
		if err != nil {
			break
		}
		var req IncomingMessage
		if err := json.Unmarshal(raw, &req); err != nil {
			continue
		}

		switch req.Action {
		case "ping":
			st := shared.LoadUIState(statePath)
			sendMessage(OutgoingMessage{ID: req.ID, OK: true, Version: "1.1.0", State: &st})

		case "setAppearance":
			st := shared.LoadUIState(statePath)
			if req.Layout != "" {
				st.Layout = shared.ValidLayout(req.Layout)
			}
			if req.Theme != "" {
				st.Theme = shared.ValidTheme(req.Theme)
			}
			if req.HttpsOnly != nil {
				st.HttpsOnly = *req.HttpsOnly
			}
			if req.StrictPrivacy != nil {
				st.StrictPrivacy = *req.StrictPrivacy
			}
			if err := shared.SaveUIState(statePath, st); err != nil {
				sendMessage(OutgoingMessage{ID: req.ID, OK: false, Error: err.Error()})
				continue
			}
			if err := shared.ApplyProfileFiles(profileDir, st); err != nil {
				sendMessage(OutgoingMessage{ID: req.ID, OK: false, Error: err.Error()})
				continue
			}
			sendMessage(OutgoingMessage{ID: req.ID, OK: true, State: &st})

		case "openSyncPortal":
			if len(req.Snapshot) > 0 {
				snapshotMu.Lock()
				localSnapshot = req.Snapshot
				snapshotMu.Unlock()
			}
			port, err := ensureSyncServer(appDir)
			if err != nil {
				sendMessage(OutgoingMessage{ID: req.ID, OK: false, Error: err.Error()})
				continue
			}
			sendMessage(OutgoingMessage{
				ID:  req.ID,
				OK:  true,
				URL: fmt.Sprintf("http://localhost:%d/sync.html", port),
			})

		case "translate":
			go func(id, lang string, segs []TextSegment) {
				res := translateSegments(segs, lang)
				sendMessage(OutgoingMessage{ID: id, OK: true, Segments: res})
			}(req.ID, req.TargetLang, req.Segments)

		case "fetchFilterList":
			go func(id, targetURL string) {
				text, err := fetchRemoteFilterList(targetURL)
				if err != nil {
					sendMessage(OutgoingMessage{ID: id, OK: false, Error: err.Error()})
					return
				}
				sendMessage(OutgoingMessage{ID: id, OK: true, Text: text})
			}(req.ID, req.URL)

		default:
			sendMessage(OutgoingMessage{ID: req.ID, OK: false, Error: "unknown action"})
		}
	}
}
