#!/usr/bin/env python3
from http.server import BaseHTTPRequestHandler, HTTPServer
import json
class Receiver(BaseHTTPRequestHandler):
    def do_POST(self):
        data = self.rfile.read(min(int(self.headers.get("Content-Length", "0")), 1000000))
        print(json.dumps(json.loads(data)), flush=True)
        self.send_response(200)
        self.end_headers()
HTTPServer(("127.0.0.1", 9095), Receiver).serve_forever()
