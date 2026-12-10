"""Expose the disposable engine for reads and one explicitly selected fixture operation."""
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
    def dispatch(self):
        path = urlsplit(self.path)
        if path.path == "/_potpourri/fixture":
            identity = (f"potpourri-docker-fixture-{sys.argv[3]}".encode()
                        if len(sys.argv) == 4 else b"potpourri-docker-read-only")
            self.send_response(200)
            self.send_header("Content-Length", str(len(identity)))
            self.end_headers()
            if self.command == "GET":
                self.wfile.write(identity)
            return
        endpoint = re.sub(r"^/v[0-9.]+/", "/", path.path)
        allowed = {"/_ping", "/version", "/info", "/containers/json", "/images/json", "/networks", "/volumes"}
        read = endpoint in allowed or re.fullmatch(r"/containers/[0-9a-f]{12,64}/(?:json|logs)", endpoint)
        operation = sys.argv[3] if len(sys.argv) == 4 else None
        suffix = "" if operation == "delete" else f"/{operation}"
        method = "DELETE" if operation == "delete" else "POST"
        allowed_mutation = (operation is not None and self.command == method
                            and endpoint == f"/containers/{sys.argv[2]}{suffix}"
                            and self.headers.get("Content-Length", "0") == "0"
                            and "Transfer-Encoding" not in self.headers)
        if not (read if self.command in ("GET", "HEAD") else allowed_mutation):
            self.send_error(403)
            return
        query = parse_qsl(path.query)
        if self.command == "POST":
            query = [("t", "2")] if endpoint.endswith("/stop") else []
        elif self.command == "DELETE":
            query = [("force", "false"), ("v", "false")]
        elif endpoint.endswith("/logs"):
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
            if self.command != "HEAD":
                self.wfile.write(body)
        finally:
            upstream.close()

    do_GET = dispatch
    do_HEAD = dispatch
    do_POST = dispatch
    do_DELETE = dispatch

class Server(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True

if len(sys.argv) not in (2, 4) or (len(sys.argv) == 4 and (
        not re.fullmatch(r"[0-9a-f]{64}", sys.argv[2]) or sys.argv[3] not in ("start", "stop", "delete"))):
    raise SystemExit("Expected the guest socket path and optionally the fixture container ID and operation")
with Server(("0.0.0.0", 18081), DockerFixture) as server:
    server.serve_forever()
