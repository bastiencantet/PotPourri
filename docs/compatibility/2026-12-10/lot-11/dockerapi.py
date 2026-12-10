"""Expose a disposable Docker engine through a limited read-only HTTP interface."""
import http.client
import re
import socket
import socketserver
import sys
from http.server import BaseHTTPRequestHandler
from urllib.parse import parse_qsl, urlencode, urlsplit

class UnixConnection(http.client.HTTPConnection):
    def connect(self):
        self.sock = socket.socket(socket.AF_UNIX, socket.SOCK_STREAM)
        self.sock.settimeout(self.timeout)
        self.sock.connect(sys.argv[1])

class DockerFixture(BaseHTTPRequestHandler):
    def do_GET(self):
        path = urlsplit(self.path)
        if path.path == "/_potpourri/fixture":
            identity = b"potpourri-docker-read-only"
            self.send_response(200)
            self.send_header("Content-Length", str(len(identity)))
            self.end_headers()
            if self.command == "GET":
                self.wfile.write(identity)
            return
        endpoint = re.sub(r"^/v[0-9.]+/", "/", path.path)
        allowed = {"/_ping", "/version", "/info", "/containers/json", "/images/json", "/networks", "/volumes"}
        if endpoint not in allowed and not re.fullmatch(r"/containers/[0-9a-f]{12,64}/(?:json|logs)", endpoint):
            self.send_error(403)
            return
        query = parse_qsl(path.query)
        if endpoint.endswith("/logs"):
            query = [(key, value) for key, value in query if key != "follow"] + [("follow", "false")]
        url = path.path + ("?" + urlencode(query) if query else "")
        upstream = UnixConnection("localhost", timeout=10)
        try:
            upstream.request(self.command, url)
            reply = upstream.getresponse()
            body = reply.read(4 * 1024 * 1024 + 1)
            if len(body) > 4 * 1024 * 1024:
                self.send_error(413)
                return
            self.send_response(reply.status)
            for header in ("Content-Type", "API-Version", "Docker-Experimental", "Ostype"):
                if value := reply.getheader(header):
                    self.send_header(header, value)
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            if self.command == "GET":
                self.wfile.write(body)
        finally:
            upstream.close()

    do_HEAD = do_GET

    def do_POST(self):
        self.send_error(403)

class Server(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True

with Server(("0.0.0.0", 18081), DockerFixture) as server:
    server.serve_forever()
