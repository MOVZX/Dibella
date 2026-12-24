package server

import "strings"

// RewriteMedia replaces the Civitai CDN hosts with the public base so the
// client fetches media from the backend. The path is left intact, so all
// client-side URL logic keeps working.
func RewriteMedia(body []byte, publicBase string) []byte {
	s := string(body)
	s = strings.ReplaceAll(s, "https://image.civitai.com/", publicBase+"/")
	s = strings.ReplaceAll(s, "http://image.civitai.com/", publicBase+"/")
	s = strings.ReplaceAll(s, "https://image-b2.civitai.com/", publicBase+"/")
	s = strings.ReplaceAll(s, "http://image-b2.civitai.com/", publicBase+"/")
	return []byte(s)
}
