package main

/*
#include <stdlib.h>
*/
import "C"

import (
	"fmt"
	"log"
	"sort"
	"strings"
	"sync"
	"unsafe"

	"demo/node"
	"demo/p2craft"

	"github.com/libp2p/go-libp2p/core/peer"
)

const (
	StatusDisconnected = 0
	StatusConnected    = 1
	StatusError        = 2
)

type Tunnel struct {
	Proxy *p2craft.TCPProxy
	Addr  string
}

var (
	mu            sync.Mutex
	hostNode      *node.Node
	tunnels       = make(map[string]*Tunnel)
	status        = StatusDisconnected
	protectedPeer peer.ID
)

const protectTag = "p2craft-game"

//export Connect
func Connect() C.int {
	mu.Lock()
	defer mu.Unlock()

	if status == StatusConnected {
		return 0
	}

	n := node.NewNode(false, "")

	go n.MonitorDHT()
	go n.WatchAutoRelay()

	if err := n.Start(); err != nil {
		log.Println(err)
		status = StatusError
		return -1
	}

	hostNode = n
	status = StatusConnected

	return 0
}

//export GetStatus
func GetStatus() C.int {
	mu.Lock()
	defer mu.Unlock()

	return C.int(status)
}

//export CreateTunnel
func CreateTunnel(remoteID *C.char) *C.char {
	id := C.GoString(remoteID)

	mu.Lock()
	defer mu.Unlock()

	if status != StatusConnected {
		return nil
	}

	if _, exists := tunnels[id]; exists {
		return C.CString(tunnels[id].Addr)
	}

	serverID, err := peer.Decode(id)
	if err != nil {
		return nil
	}

	proxy := p2craft.NewTCPProxy(hostNode.Host, hostNode.Idht, serverID)

	if err := proxy.Start("127.0.0.1:0"); err != nil {
		return nil
	}

	addr := proxy.Addr()

	tunnels[id] = &Tunnel{
		Proxy: proxy,
		Addr:  addr,
	}

	return C.CString(addr)
}

//export FreeString
func FreeString(ptr *C.char) {
	C.free(unsafe.Pointer(ptr))
}

//export Disconnect
func Disconnect() C.int {
	mu.Lock()
	defer mu.Unlock()

	for _, tunnel := range tunnels {
		tunnel.Proxy.Close()
	}

	tunnels = make(map[string]*Tunnel)

	if hostNode != nil {
		hostNode = nil
		for i := range tunnels {
			tunnel := tunnels[i]
			if err := tunnel.Proxy.Close(); err != nil {
				log.Println("Failed to close the tunnel for:", tunnel.Addr)
			}
		}
	}

	status = StatusDisconnected
	return 0
}

//export GetInfo
func GetInfo() *C.char {
	mu.Lock()
	defer mu.Unlock()

	var lines []string
	add := func(format string, args ...any) {
		lines = append(lines, fmt.Sprintf(format, args...))
	}

	if status != StatusConnected || hostNode == nil {
		return C.CString("P2Craft: node is not running")
	}

	h := hostNode.Host

	// General
	add("P2Craft: running")
	add("Peer ID: %s", h.ID())

	// DHT
	add("DHT: %d peers in routing table", len(hostNode.Idht.RoutingTable().ListPeers()))
	add("Connected peers: %d", len(h.Network().Peers()))

	// Addresses (relay ones contain /p2p-circuit)
	relay := 0
	for _, a := range h.Addrs() {
		if strings.Contains(a.String(), "/p2p-circuit") {
			relay++
		}
	}
	add("Addresses: %d total, %d via relay", len(h.Addrs()), relay)

	// Tunnels
	add("Tunnels: %d", len(tunnels))

	ids := make([]string, 0, len(tunnels))
	for id := range tunnels {
		ids = append(ids, id)
	}
	sort.Strings(ids)

	for i, id := range ids {
		t := tunnels[id]
		add(" #%d %s -> %s", i+1, id, t.Addr)

		pid, err := peer.Decode(id)
		if err != nil {
			continue
		}

		conns := h.Network().ConnsToPeer(pid)
		if len(conns) == 0 {
			add("    link: none")
			continue
		}
		for _, c := range conns {
			addr := c.RemoteMultiaddr().String()
			kind := "direct"
			if strings.Contains(addr, "/p2p-circuit") {
				kind = "RELAY"
			}
			add("    link: %s %s", kind, addr)
		}
	}

	return C.CString(strings.Join(lines, "\n"))
}

//export Protect
func Protect(tunnelAddr *C.char) C.int {
	addr := C.GoString(tunnelAddr)

	mu.Lock()
	defer mu.Unlock()

	if status != StatusConnected || hostNode == nil {
		return -1
	}

	var id string
	for key, t := range tunnels {
		if t.Addr == addr {
			id = key
			break
		}
	}
	if id == "" {
		return -2 // no tunnel with this address
	}

	pid, err := peer.Decode(id)
	if err != nil {
		return -3 // bad peer ID
	}

	cm := hostNode.Host.ConnManager()

	// Release a previously protected peer, if it is a different one.
	if protectedPeer != "" && protectedPeer != pid {
		cm.Unprotect(protectedPeer, protectTag)
	}

	cm.Protect(pid, protectTag)
	protectedPeer = pid

	// Close other tunnels for the game

	for key, t := range tunnels {
		if key == id {
			continue
		}

		delete(tunnels, key) // Я тебе породив, я тебе і вб'ю

		go func(addr string, proxy *p2craft.TCPProxy) {
			if err := proxy.Close(); err != nil {
				log.Println("Failed to close tunnel:", addr, err)
			}
		}(t.Addr, t.Proxy)
	}

	return 0
}

//export Unprotect
func Unprotect() C.int {
	mu.Lock()
	defer mu.Unlock()

	if protectedPeer == "" {
		return 0
	}

	if hostNode != nil {
		hostNode.Host.ConnManager().Unprotect(protectedPeer, protectTag)
	}
	protectedPeer = ""

	return 0
}

func main() {}
