// gdl 是一个随 APK 分发的最小化多连接 HTTP 下载器。
//
// 它同时接受 curl 风格参数（--location/-o/--header/--cookie/--continue-at/
// --retry/--limit-rate/--proxy/--insecure），因此可以被 yt-dlp 当作外部下载器
// 调用：yt-dlp 以可执行文件名识别下载器，安装时会把本文件软链成 "curl"。
package main

import (
	"bufio"
	"crypto/tls"
	"errors"
	"fmt"
	"io"
	"net"
	"net/http"
	"net/url"
	"os"
	"path/filepath"
	"strconv"
	"strings"
	"sync"
	"sync/atomic"
	"time"
)

const (
	gdlVersion = "1.0.0"
	minChunk   = 1 << 20
	maxChunk   = 16 << 20
)

type config struct {
	output      string
	url         string
	connections int
	chunkSize   int64
	retries     int
	limitRate   int64
	maxFileSize int64
	proxy       string
	insecure    bool
	silent      bool
	verbose     bool
	continueAt  string
	headers     []string
	cookieSpec  string
}

func main() {
	cfg, err := parseArgs(os.Args[1:])
	if err != nil {
		fmt.Fprintln(os.Stderr, "gdl: "+err.Error())
		os.Exit(2)
	}
	if cfg == nil {
		return
	}
	if err := run(cfg); err != nil {
		fmt.Fprintln(os.Stderr, "gdl: "+err.Error())
		os.Exit(1)
	}
}

func parseArgs(args []string) (*config, error) {
	cfg := &config{
		connections: envInt("GDL_CONNECTIONS", 8),
		chunkSize:   int64(envInt("GDL_CHUNK_MIB", 4)) << 20,
		retries:     3,
	}
	var positional []string
	for i := 0; i < len(args); i++ {
		arg := args[i]
		name, inline, hasInline := strings.Cut(arg, "=")
		next := func() (string, error) {
			if hasInline {
				return inline, nil
			}
			if i+1 >= len(args) {
				return "", errors.New("参数 " + name + " 缺少取值")
			}
			i++
			return args[i], nil
		}
		switch name {
		case "--":
			positional = append(positional, args[i+1:]...)
			i = len(args)
		case "-V", "--version":
			printVersion()
			return nil, nil
		case "-h", "--help":
			printUsage()
			return nil, nil
		case "-o", "--output":
			value, err := next()
			if err != nil {
				return nil, err
			}
			cfg.output = value
		case "-H", "--header":
			value, err := next()
			if err != nil {
				return nil, err
			}
			cfg.headers = append(cfg.headers, value)
		case "--cookie", "-b":
			value, err := next()
			if err != nil {
				return nil, err
			}
			cfg.cookieSpec = value
		case "--continue-at", "-C":
			value, err := next()
			if err != nil {
				return nil, err
			}
			cfg.continueAt = value
		case "--retry":
			value, err := next()
			if err != nil {
				return nil, err
			}
			if parsed, convErr := strconv.Atoi(value); convErr == nil && parsed >= 0 {
				cfg.retries = parsed
			}
		case "--limit-rate":
			value, err := next()
			if err != nil {
				return nil, err
			}
			if parsed, convErr := parseSize(value); convErr == nil {
				cfg.limitRate = parsed
			}
		case "--max-filesize":
			value, err := next()
			if err != nil {
				return nil, err
			}
			if parsed, convErr := parseSize(value); convErr == nil {
				cfg.maxFileSize = parsed
			}
		case "--proxy", "-x":
			value, err := next()
			if err != nil {
				return nil, err
			}
			cfg.proxy = value
		case "-n", "--connections":
			value, err := next()
			if err != nil {
				return nil, err
			}
			if parsed, convErr := strconv.Atoi(value); convErr == nil {
				cfg.connections = parsed
			}
		case "--chunk-size":
			value, err := next()
			if err != nil {
				return nil, err
			}
			if parsed, convErr := parseSize(value); convErr == nil {
				cfg.chunkSize = parsed
			}
		case "--insecure", "-k":
			cfg.insecure = true
		case "--silent", "-s":
			cfg.silent = true
		case "--verbose", "-v":
			cfg.verbose = true
		case "--location", "-L", "--compressed", "--fail", "--fail-with-body",
			"--no-buffer", "--progress-bar", "--http1.1", "--http2":
			// 语义已内建或对下载结果无影响，接受但忽略。
		case "--interface", "--max-redirs", "--connect-timeout", "--speed-limit",
			"--speed-time", "--retry-delay", "--retry-max-time":
			if _, err := next(); err != nil {
				return nil, err
			}
		default:
			if strings.HasPrefix(arg, "-") {
				// 未知开关：忽略，避免把它的取值误当成 URL。
				continue
			}
			positional = append(positional, arg)
		}
	}
	if len(positional) == 0 {
		printUsage()
		return nil, errors.New("缺少下载地址")
	}
	cfg.url = positional[0]
	if cfg.output == "" {
		cfg.output = filepath.Base(strings.SplitN(cfg.url, "?", 2)[0])
	}
	if cfg.connections < 1 {
		cfg.connections = 1
	}
	if cfg.connections > 64 {
		cfg.connections = 64
	}
	if cfg.chunkSize < minChunk {
		cfg.chunkSize = minChunk
	}
	if cfg.chunkSize > maxChunk {
		cfg.chunkSize = maxChunk
	}
	return cfg, nil
}

func printVersion() {
	// yt-dlp 用 `-V` 的输出判断 curl 兼容下载器是否可用，第一行必须是三段式。
	fmt.Printf("curl 8.5.0 (gdl) gdl/%s\n", gdlVersion)
	fmt.Println("Protocols: http https")
}

func printUsage() {
	fmt.Println("gdl " + gdlVersion + " - 多连接 HTTP 下载器")
	fmt.Println("用法: gdl [选项] URL")
	fmt.Println("  -o, --output PATH        输出文件")
	fmt.Println("  -n, --connections N      并发连接数（默认 8）")
	fmt.Println("      --chunk-size SIZE    单个分段大小（默认 4M）")
	fmt.Println("  -H, --header 'K: V'      附加请求头，可重复")
	fmt.Println("      --cookie FILE|-      Netscape Cookie 文件，'-' 表示标准输入")
	fmt.Println("  -C, --continue-at -      从已有文件大小续传")
	fmt.Println("      --retry N            失败重试次数（默认 3）")
	fmt.Println("      --limit-rate RATE    限速，例如 2M")
	fmt.Println("      --proxy URL          HTTP 代理")
	fmt.Println("  -k, --insecure           跳过证书校验")
	fmt.Println("  -s, --silent             不输出进度")
	fmt.Println("  -V, --version            版本信息")
}

func run(cfg *config) error {
	target, err := url.Parse(cfg.url)
	if err != nil || target.Host == "" {
		return errors.New("下载地址无效：" + cfg.url)
	}
	header := http.Header{}
	var cookieHeader string
	for _, raw := range cfg.headers {
		key, value, ok := strings.Cut(raw, ":")
		if !ok {
			continue
		}
		key = strings.TrimSpace(key)
		value = strings.TrimSpace(value)
		if strings.EqualFold(key, "cookie") {
			cookieHeader = joinCookie(cookieHeader, value)
			continue
		}
		header.Set(key, value)
	}
	jar, err := readCookies(cfg.cookieSpec)
	if err != nil {
		return err
	}
	if jar != nil {
		cookieHeader = joinCookie(cookieHeader, jar.forURL(target))
	}
	if cookieHeader != "" {
		header.Set("Cookie", cookieHeader)
	}
	header.Set("Accept-Encoding", "identity")
	if header.Get("User-Agent") == "" {
		header.Set("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
	}

	client, err := buildClient(cfg)
	if err != nil {
		return err
	}
	down := &downloader{cfg: cfg, client: client, header: header, url: cfg.url}

	size, ranged, err := down.probe()
	if err != nil {
		return err
	}
	if cfg.maxFileSize > 0 && size > cfg.maxFileSize {
		return fmt.Errorf("文件大小 %d 超过 --max-filesize 限制", size)
	}
	if err := os.MkdirAll(filepath.Dir(absPath(cfg.output)), 0o755); err != nil {
		return err
	}

	start := int64(0)
	if cfg.continueAt == "-" {
		if info, statErr := os.Stat(cfg.output); statErr == nil && info.Size() > 0 {
			start = info.Size()
		}
	} else if cfg.continueAt != "" && cfg.continueAt != "0" {
		if parsed, convErr := strconv.ParseInt(cfg.continueAt, 10, 64); convErr == nil && parsed > 0 {
			start = parsed
		}
	}
	down.total = size
	down.base = start
	if size > 0 && start > size {
		start = 0
		if err := os.Truncate(cfg.output, 0); err != nil && !os.IsNotExist(err) {
			return err
		}
	}
	if size > 0 && start == size {
		if !cfg.silent {
			fmt.Fprintf(os.Stderr, "[download] 100%% of %s\n", humanBytes(size))
		}
		return nil
	}

	stopProgress := down.startProgress()
	defer stopProgress()

	if size > 0 && ranged && cfg.connections > 1 && size-start > minChunk {
		if err := down.parallel(start); err == nil {
			down.report(true)
			return nil
		} else if !cfg.silent {
			fmt.Fprintln(os.Stderr, "[download] 分段下载失败，改用单连接："+err.Error())
			down.done.Store(0)
		}
	}
	if err := down.single(start); err != nil {
		return err
	}
	down.report(true)
	return nil
}

type downloader struct {
	cfg    *config
	client *http.Client
	header http.Header
	url    string
	total  int64
	base   int64
	done   atomic.Int64
}

func (d *downloader) probe() (int64, bool, error) {
	request, err := http.NewRequest(http.MethodHead, d.url, nil)
	if err != nil {
		return 0, false, err
	}
	request.Header = d.header.Clone()
	response, err := d.client.Do(request)
	if err == nil {
		response.Body.Close()
		if response.StatusCode == http.StatusOK {
			size := response.ContentLength
			ranged := strings.Contains(strings.ToLower(response.Header.Get("Accept-Ranges")), "bytes")
			if size > 0 {
				return size, ranged, nil
			}
		}
	}
	// 部分源站禁止 HEAD，退化为请求一个字节并读取 Content-Range。
	request, err = http.NewRequest(http.MethodGet, d.url, nil)
	if err != nil {
		return 0, false, err
	}
	request.Header = d.header.Clone()
	request.Header.Set("Range", "bytes=0-0")
	response, err = d.client.Do(request)
	if err != nil {
		return 0, false, err
	}
	defer response.Body.Close()
	if response.StatusCode == http.StatusPartialContent {
		if _, _, total, ok := parseContentRange(response.Header.Get("Content-Range")); ok && total > 0 {
			return total, true, nil
		}
	}
	if response.StatusCode == http.StatusOK {
		return response.ContentLength, false, nil
	}
	return 0, false, fmt.Errorf("探测失败：HTTP %d", response.StatusCode)
}

func (d *downloader) parallel(start int64) error {
	remaining := d.total - start
	chunkSize := d.cfg.chunkSize
	chunks := int((remaining + chunkSize - 1) / chunkSize)
	if chunks > d.cfg.connections {
		chunks = d.cfg.connections
		if chunks < 1 {
			chunks = 1
		}
		chunkSize = (remaining + int64(chunks) - 1) / int64(chunks)
	}
	limiter := newLimiter(d.cfg.limitRate)
	errs := make([]error, chunks)
	var wg sync.WaitGroup
	for index := 0; index < chunks; index++ {
		begin := start + int64(index)*chunkSize
		end := begin + chunkSize - 1
		if end > d.total-1 {
			end = d.total - 1
		}
		wg.Add(1)
		go func(index int, begin, end int64) {
			defer wg.Done()
			errs[index] = d.fetchRange(index, begin, end, limiter)
		}(index, begin, end)
	}
	wg.Wait()
	for _, failure := range errs {
		if failure != nil {
			d.cleanupParts()
			return failure
		}
	}
	if err := d.assemble(start, chunks); err != nil {
		d.cleanupParts()
		return err
	}
	d.cleanupParts()
	return nil
}

func (d *downloader) partPath(index int) string {
	return fmt.Sprintf("%s.gdl%03d", d.cfg.output, index)
}

func (d *downloader) cleanupParts() {
	matches, err := filepath.Glob(d.cfg.output + ".gdl*")
	if err != nil {
		return
	}
	for _, match := range matches {
		_ = os.Remove(match)
	}
}

func (d *downloader) fetchRange(index int, begin, end int64, limiter *limiter) error {
	expected := end - begin + 1
	var lastErr error
	for attempt := 0; attempt <= d.cfg.retries; attempt++ {
		if attempt > 0 {
			time.Sleep(time.Duration(attempt) * 500 * time.Millisecond)
		}
		var written atomic.Int64
		err := d.fetchRangeOnce(index, begin, end, limiter, &written)
		if err == nil {
			if info, statErr := os.Stat(d.partPath(index)); statErr == nil && info.Size() == expected {
				return nil
			}
			lastErr = fmt.Errorf("分段 %d 长度不完整", index)
		} else {
			lastErr = err
		}
		// 回滚本次尝试已计入的字节，避免进度虚高。
		d.done.Add(-written.Load())
	}
	return lastErr
}

func (d *downloader) fetchRangeOnce(index int, begin, end int64, limiter *limiter, written *atomic.Int64) error {
	request, err := http.NewRequest(http.MethodGet, d.url, nil)
	if err != nil {
		return err
	}
	request.Header = d.header.Clone()
	request.Header.Set("Range", fmt.Sprintf("bytes=%d-%d", begin, end))
	response, err := d.client.Do(request)
	if err != nil {
		return err
	}
	defer response.Body.Close()
	if response.StatusCode != http.StatusPartialContent {
		return fmt.Errorf("分段请求返回 HTTP %d", response.StatusCode)
	}
	file, err := os.Create(d.partPath(index))
	if err != nil {
		return err
	}
	defer file.Close()
	if err := copyWithLimit(file, response.Body, limiter, &d.done, written); err != nil {
		return err
	}
	return file.Sync()
}

func (d *downloader) assemble(start int64, chunks int) error {
	flags := os.O_CREATE | os.O_WRONLY
	if start > 0 {
		flags |= os.O_APPEND
	} else {
		flags |= os.O_TRUNC
	}
	target, err := os.OpenFile(d.cfg.output, flags, 0o644)
	if err != nil {
		return err
	}
	defer target.Close()
	for index := 0; index < chunks; index++ {
		part, openErr := os.Open(d.partPath(index))
		if openErr != nil {
			return openErr
		}
		_, copyErr := io.CopyBuffer(target, part, make([]byte, 256<<10))
		part.Close()
		if copyErr != nil {
			return copyErr
		}
	}
	return target.Sync()
}

func (d *downloader) single(start int64) error {
	var lastErr error
	for attempt := 0; attempt <= d.cfg.retries; attempt++ {
		if attempt > 0 {
			time.Sleep(time.Duration(attempt) * 500 * time.Millisecond)
		}
		lastErr = d.singleOnce(start)
		if lastErr == nil {
			return nil
		}
		if info, statErr := os.Stat(d.cfg.output); statErr == nil && d.total > 0 && info.Size() == d.total {
			return nil
		}
	}
	return lastErr
}

func (d *downloader) singleOnce(start int64) error {
	request, err := http.NewRequest(http.MethodGet, d.url, nil)
	if err != nil {
		return err
	}
	request.Header = d.header.Clone()
	if start > 0 {
		request.Header.Set("Range", fmt.Sprintf("bytes=%d-", start))
	}
	response, err := d.client.Do(request)
	if err != nil {
		return err
	}
	defer response.Body.Close()
	if response.StatusCode != http.StatusOK && response.StatusCode != http.StatusPartialContent {
		return fmt.Errorf("下载失败：HTTP %d", response.StatusCode)
	}
	appendMode := response.StatusCode == http.StatusPartialContent && start > 0
	flags := os.O_CREATE | os.O_WRONLY
	if appendMode {
		flags |= os.O_APPEND
	} else {
		flags |= os.O_TRUNC
	}
	file, err := os.OpenFile(d.cfg.output, flags, 0o644)
	if err != nil {
		return err
	}
	defer file.Close()
	if !appendMode {
		d.done.Store(0)
	}
	offset := int64(0)
	if appendMode {
		offset = start
	}
	file.Seek(offset, io.SeekStart)
	counter := &countingWriter{file: file, done: &d.done, limiter: newLimiter(d.cfg.limitRate)}
	if _, err := io.CopyBuffer(counter, response.Body, make([]byte, 256<<10)); err != nil {
		return err
	}
	if err := file.Sync(); err != nil {
		return err
	}
	if d.total > 0 {
		if info, statErr := file.Stat(); statErr == nil && info.Size() != d.total {
			return fmt.Errorf("文件长度不完整：%d/%d", info.Size(), d.total)
		}
	}
	return nil
}

func (d *downloader) startProgress() func() {
	if d.cfg.silent {
		return func() {}
	}
	stop := make(chan struct{})
	done := make(chan struct{})
	go func() {
		defer close(done)
		ticker := time.NewTicker(250 * time.Millisecond)
		defer ticker.Stop()
		var lastBytes int64
		var lastAt = time.Now()
		for {
			select {
			case <-stop:
				return
			case <-ticker.C:
				current := d.done.Load()
				elapsed := time.Since(lastAt).Seconds()
				speed := int64(0)
				if elapsed > 0 {
					speed = int64(float64(current-lastBytes) / elapsed)
				}
				lastBytes, lastAt = current, time.Now()
				fmt.Fprint(os.Stderr, d.progressLine(d.base+current, speed)+"\n")
			}
		}
	}()
	return func() {
		close(stop)
		<-done
	}
}

func (d *downloader) progressLine(overall, speed int64) string {
	percent := 0.0
	if d.total > 0 {
		percent = float64(overall) * 100 / float64(d.total)
	}
	line := fmt.Sprintf("[download] %5.1f%% of %s", percent, humanBytes(d.total))
	if speed > 0 {
		line += " at " + humanBytes(speed) + "/s"
	}
	if d.total > 0 && speed > 0 {
		remaining := d.total - overall
		if remaining < 0 {
			remaining = 0
		}
		line += " ETA " + humanDuration(remaining/speed)
	}
	return line
}

func (d *downloader) report(finished bool) {
	if d.cfg.silent || !finished {
		return
	}
	fmt.Fprintf(os.Stderr, "[download] 100%% of %s\n", humanBytes(d.total))
}

func buildClient(cfg *config) (*http.Client, error) {
	transport := &http.Transport{
		Proxy: http.ProxyFromEnvironment,
		DialContext: (&net.Dialer{
			Timeout:   30 * time.Second,
			KeepAlive: 30 * time.Second,
		}).DialContext,
		TLSClientConfig:       &tls.Config{InsecureSkipVerify: cfg.insecure},
		TLSHandshakeTimeout:   20 * time.Second,
		ResponseHeaderTimeout: 30 * time.Second,
		MaxIdleConnsPerHost:   cfg.connections,
		IdleConnTimeout:       60 * time.Second,
		ForceAttemptHTTP2:     true,
	}
	if cfg.proxy != "" {
		parsed, err := url.Parse(cfg.proxy)
		if err != nil {
			return nil, errors.New("代理地址无效：" + cfg.proxy)
		}
		if strings.HasPrefix(parsed.Scheme, "socks") {
			if !cfg.silent {
				fmt.Fprintln(os.Stderr, "[download] gdl 不支持 SOCKS 代理，已忽略")
			}
		} else {
			transport.Proxy = http.ProxyURL(parsed)
		}
	}
	return &http.Client{Transport: transport}, nil
}

type limiter struct {
	rate int64
	mu   sync.Mutex
	next time.Time
}

func newLimiter(rate int64) *limiter { return &limiter{rate: rate} }

func (l *limiter) wait(bytes int) {
	if l == nil || l.rate <= 0 || bytes <= 0 {
		return
	}
	l.mu.Lock()
	now := time.Now()
	if l.next.Before(now) {
		l.next = now
	}
	l.next = l.next.Add(time.Duration(int64(bytes) * int64(time.Second) / l.rate))
	target := l.next
	l.mu.Unlock()
	time.Sleep(time.Until(target))
}

type countingWriter struct {
	file    io.Writer
	done    *atomic.Int64
	limiter *limiter
}

func (w *countingWriter) Write(p []byte) (int, error) {
	w.limiter.wait(len(p))
	written, err := w.file.Write(p)
	w.done.Add(int64(written))
	return written, err
}

func copyWithLimit(dst io.Writer, src io.Reader, limit *limiter, done *atomic.Int64, extra *atomic.Int64) error {
	buffer := make([]byte, 256<<10)
	for {
		count, err := src.Read(buffer)
		if count > 0 {
			limit.wait(count)
			written, writeErr := dst.Write(buffer[:count])
			done.Add(int64(written))
			if extra != nil {
				extra.Add(int64(written))
			}
			if writeErr != nil {
				return writeErr
			}
		}
		if err == io.EOF {
			return nil
		}
		if err != nil {
			return err
		}
	}
}

type cookie struct {
	domain string
	path   string
	secure bool
	name   string
	value  string
}

type cookieJar []cookie

func (j cookieJar) forURL(target *url.URL) string {
	host := strings.ToLower(target.Hostname())
	secure := target.Scheme == "https"
	var parts []string
	for _, item := range j {
		if item.secure && !secure {
			continue
		}
		domain := strings.ToLower(strings.TrimPrefix(item.domain, "."))
		if domain != "" && host != domain && !strings.HasSuffix(host, "."+domain) {
			continue
		}
		parts = append(parts, item.name+"="+item.value)
	}
	return strings.Join(parts, "; ")
}

func readCookies(spec string) (cookieJar, error) {
	if spec == "" || spec == "-" && !stdinHasData() {
		return nil, nil
	}
	var reader io.Reader
	switch spec {
	case "-":
		reader = os.Stdin
	default:
		file, err := os.Open(spec)
		if err != nil {
			return nil, nil
		}
		defer file.Close()
		reader = file
	}
	var jar cookieJar
	scanner := bufio.NewScanner(reader)
	scanner.Buffer(make([]byte, 0, 64<<10), 1<<20)
	for scanner.Scan() {
		line := strings.TrimSpace(scanner.Text())
		if line == "" {
			continue
		}
		httpOnly := strings.HasPrefix(line, "#HttpOnly_")
		if strings.HasPrefix(line, "#") && !httpOnly {
			continue
		}
		if httpOnly {
			line = strings.TrimPrefix(line, "#HttpOnly_")
		}
		fields := strings.Split(line, "\t")
		if len(fields) < 7 {
			continue
		}
		jar = append(jar, cookie{
			domain: fields[0],
			path:   fields[2],
			secure: strings.EqualFold(fields[3], "TRUE"),
			name:   fields[5],
			value:  fields[6],
		})
	}
	return jar, scanner.Err()
}

var stdinChecked atomic.Bool
var stdinAvailable bool

func stdinHasData() bool {
	if stdinChecked.Load() {
		return stdinAvailable
	}
	stdinChecked.Store(true)
	info, err := os.Stdin.Stat()
	stdinAvailable = err == nil && info.Mode()&os.ModeCharDevice == 0
	return stdinAvailable
}

func joinCookie(existing, extra string) string {
	existing = strings.TrimSpace(strings.TrimSuffix(strings.TrimSpace(existing), ";"))
	extra = strings.TrimSpace(strings.TrimSuffix(strings.TrimSpace(extra), ";"))
	switch {
	case existing == "":
		return extra
	case extra == "":
		return existing
	default:
		return existing + "; " + extra
	}
}

func parseContentRange(value string) (int64, int64, int64, bool) {
	value = strings.TrimSpace(value)
	if !strings.HasPrefix(value, "bytes ") {
		return 0, 0, 0, false
	}
	value = strings.TrimPrefix(value, "bytes ")
	rangePart, totalPart, ok := strings.Cut(value, "/")
	if !ok {
		return 0, 0, 0, false
	}
	beginPart, endPart, ok := strings.Cut(rangePart, "-")
	if !ok {
		return 0, 0, 0, false
	}
	begin, err1 := strconv.ParseInt(beginPart, 10, 64)
	end, err2 := strconv.ParseInt(endPart, 10, 64)
	total, err3 := strconv.ParseInt(strings.TrimSpace(totalPart), 10, 64)
	if err1 != nil || err2 != nil {
		return 0, 0, 0, false
	}
	if err3 != nil {
		return begin, end, 0, true
	}
	return begin, end, total, true
}

func parseSize(value string) (int64, error) {
	value = strings.TrimSpace(value)
	if value == "" {
		return 0, errors.New("空大小")
	}
	multiplier := int64(1)
	last := value[len(value)-1]
	switch last {
	case 'k', 'K':
		multiplier = 1 << 10
		value = value[:len(value)-1]
	case 'm', 'M':
		multiplier = 1 << 20
		value = value[:len(value)-1]
	case 'g', 'G':
		multiplier = 1 << 30
		value = value[:len(value)-1]
	}
	number, err := strconv.ParseFloat(value, 64)
	if err != nil {
		return 0, err
	}
	return int64(number * float64(multiplier)), nil
}

func humanBytes(value int64) string {
	if value <= 0 {
		return "unknown"
	}
	units := []string{"B", "KiB", "MiB", "GiB", "TiB"}
	size := float64(value)
	index := 0
	for size >= 1024 && index < len(units)-1 {
		size /= 1024
		index++
	}
	if index == 0 {
		return fmt.Sprintf("%d%s", value, units[index])
	}
	return fmt.Sprintf("%.2f%s", size, units[index])
}

func humanDuration(seconds int64) string {
	if seconds < 0 {
		return "--:--"
	}
	if seconds >= 3600 {
		return fmt.Sprintf("%02d:%02d:%02d", seconds/3600, (seconds%3600)/60, seconds%60)
	}
	return fmt.Sprintf("%02d:%02d", seconds/60, seconds%60)
}

func envInt(key string, fallback int) int {
	value := strings.TrimSpace(os.Getenv(key))
	if value == "" {
		return fallback
	}
	parsed, err := strconv.Atoi(value)
	if err != nil || parsed <= 0 {
		return fallback
	}
	return parsed
}

func absPath(path string) string {
	absolute, err := filepath.Abs(path)
	if err != nil {
		return path
	}
	return absolute
}
