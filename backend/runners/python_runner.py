#!/usr/bin/env python3
import sys
import runpy
import linecache
import json
import time
import resource

if len(sys.argv) < 2:
    print(json.dumps({"type": "error", "msg": "Usage: python_runner.py <script.py>"}))
    sys.exit(2)

TARGET = sys.argv[1]

start = time.perf_counter()

def tracer(frame, event, arg):
    if event == 'line':
        fname = frame.f_code.co_filename
        lineno = frame.f_lineno
        try:
            line = linecache.getline(fname, lineno).rstrip('\n')
        except Exception:
            line = ''
        evt = {
            "type": "event",
            "event": "line",
            "filename": fname,
            "lineno": lineno,
            "line": line,
            "t": time.perf_counter() - start
        }
        print(json.dumps(evt), flush=True)
    return tracer

sys.settrace(tracer)

try:
    runpy.run_path(TARGET, run_name='__main__')
    exc = None
except SystemExit as e:
    exc = ("SystemExit", str(e.code))
except Exception as e:
    import traceback
    tb = traceback.format_exc()
    print(json.dumps({"type": "exception", "msg": str(e), "traceback": tb}), flush=True)
    exc = e

end = time.perf_counter()
ru = resource.getrusage(resource.RUSAGE_SELF)
profile = {
    "type": "profile",
    "lang": "python",
    "file": TARGET,
    "total_time_s": end - start,
    "max_rss_kb": getattr(ru, 'ru_maxrss', None)
}
print(json.dumps(profile), flush=True)