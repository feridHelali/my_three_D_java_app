#!/usr/bin/env python3
import socket, json, sys

class Mcp:
    def __init__(self, host='127.0.0.1', port=8765):
        self.s = socket.create_connection((host,port), timeout=30)
        self.f = self.s.makefile('rw', encoding='utf-8', newline='\n')
        self.id = 0
    def call(self, method, params=None):
        self.id += 1
        msg = {'jsonrpc':'2.0','id':self.id,'method':method}
        if params is not None: msg['params']=params
        self.f.write(json.dumps(msg)+'\n'); self.f.flush()
        line = self.f.readline()
        if not line: raise RuntimeError('no response')
        obj = json.loads(line)
        if 'error' in obj: raise RuntimeError(obj['error'])
        return obj.get('result')
    def tool(self, name, arguments=None):
        r = self.call('tools/call', {'name':name,'arguments':arguments or {}})
        c = r.get('content',[]) if isinstance(r,dict) else []
        if c and isinstance(c[0], dict): return c[0].get('text','')
        return str(r)
    def close(self):
        try:
            self.f.close()
        finally:
            self.s.close()

if __name__ == '__main__':
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8765
    m = Mcp(port=port)
    print(m.call('initialize', {'protocolVersion':'2024-11-05','capabilities':{},'clientInfo':{'name':'cli','version':'1'}}))
    # example: print(m.tool('scene_info'))
    m.close()
