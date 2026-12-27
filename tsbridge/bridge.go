// Package tsbridge runs a userspace Tailscale node inside the app (no Android VPN)
// and forwards a loopback port to one address on the tailnet.
package tsbridge

import (
	"context"
	"io"
	"net"
	"os"
	"sync"
	"time"

	"github.com/wlynxg/anet"
	"tailscale.com/net/netmon"
	"tailscale.com/tsnet"
)

var (
	mu       sync.Mutex
	server   *tsnet.Server
	listener net.Listener
	current  string
)

func init() {
	// Android 11+ blocks the standard interface listing
	netmon.RegisterInterfaceGetter(func() ([]netmon.Interface, error) {
		list, err := anet.Interfaces()
		if err != nil {
			return nil, err
		}
		out := make([]netmon.Interface, 0, len(list))
		for i := range list {
			addrs, err := anet.InterfaceAddrsByInterface(&list[i])
			if err != nil {
				continue
			}
			out = append(out, netmon.Interface{Interface: &list[i], AltAddrs: addrs})
		}
		return out, nil
	})
}

// Start joins the tailnet (state kept in dir) and returns a 127.0.0.1 address
// that forwards to target (host:port).
func Start(dir, hostname, target string) (string, error) {
	mu.Lock()
	defer mu.Unlock()
	if listener != nil {
		if current == target {
			return listener.Addr().String(), nil
		}
		stopLocked()
	}
	os.Setenv("HOME", dir)
	os.Setenv("TS_LOGS_DIR", dir)
	s := &tsnet.Server{Dir: dir, Hostname: hostname}
	if err := s.Start(); err != nil {
		return "", err
	}
	l, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		s.Close()
		return "", err
	}
	server, listener, current = s, l, target
	go serve(s, l, target)
	return l.Addr().String(), nil
}

func serve(s *tsnet.Server, l net.Listener, target string) {
	for {
		c, err := l.Accept()
		if err != nil {
			return
		}
		go forward(s, c, target)
	}
}

func forward(s *tsnet.Server, c net.Conn, target string) {
	defer c.Close()
	ctx, cancel := context.WithTimeout(context.Background(), 20*time.Second)
	defer cancel()
	if _, err := s.Up(ctx); err != nil { // wait until the node is connected
		return
	}
	r, err := s.Dial(ctx, "tcp", target)
	if err != nil {
		return
	}
	defer r.Close()
	done := make(chan struct{}, 2)
	go func() { io.Copy(r, c); done <- struct{}{} }()
	go func() { io.Copy(c, r); done <- struct{}{} }()
	<-done
}

// Status returns "state" or "state loginURL" (state is e.g. Running, NeedsLogin).
func Status() string {
	mu.Lock()
	s := server
	mu.Unlock()
	if s == nil {
		return "Stopped"
	}
	lc, err := s.LocalClient()
	if err != nil {
		return "Error"
	}
	ctx, cancel := context.WithTimeout(context.Background(), 3*time.Second)
	defer cancel()
	st, err := lc.StatusWithoutPeers(ctx)
	if err != nil {
		return "Error"
	}
	if st.AuthURL != "" {
		return st.BackendState + " " + st.AuthURL
	}
	return st.BackendState
}

// Stop closes the forwarder and leaves the tailnet.
func Stop() {
	mu.Lock()
	defer mu.Unlock()
	stopLocked()
}

func stopLocked() {
	if listener != nil {
		listener.Close()
		listener = nil
	}
	if server != nil {
		server.Close()
		server = nil
	}
}
