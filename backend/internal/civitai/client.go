package civitai

import (
	"fmt"
	"io"
	"net/http"
	"time"
)

type Client struct {
	http     *http.Client
	upstream string
	apiKey   string
	ua       string
}

func New(upstream, apiKey string) *Client {
	return &Client{
		http:     &http.Client{Timeout: 60 * time.Second},
		upstream: upstream,
		apiKey:   apiKey,
		ua:       "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/159.0.0.0 Safari/537.36",
	}
}

// Get fetches path from the upstream with the API key injected. It retries up
// to three times on 5xx and transport errors, and returns the status, content
// type and body of the first successful attempt.
func (c *Client) Get(path, query string) (int, string, []byte, error) {
	url := c.upstream + path
	if query != "" {
		url += "?" + query
	}

	var lastErr error

	for attempt := 0; attempt < 3; attempt++ {
		if attempt > 0 {
			time.Sleep(time.Duration(attempt) * 2 * time.Second)
		}

		req, err := http.NewRequest(http.MethodGet, url, nil)
		if err != nil {
			return 0, "", nil, err
		}
		req.Header.Set("Authorization", "Bearer "+c.apiKey)
		req.Header.Set("User-Agent", c.ua)

		resp, err := c.http.Do(req)
		if err != nil {
			lastErr = err
			continue
		}

		body, rerr := io.ReadAll(resp.Body)
		resp.Body.Close()

		if rerr != nil {
			lastErr = rerr
			continue
		}
		if resp.StatusCode >= 500 {
			lastErr = fmt.Errorf("upstream returned %d", resp.StatusCode)
			continue
		}

		return resp.StatusCode, resp.Header.Get("Content-Type"), body, nil
	}

	return 0, "", nil, lastErr
}
