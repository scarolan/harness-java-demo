import os
import socket
import time
from flask import Flask, jsonify, Response

app = Flask(__name__, static_folder="static", static_url_path="/static")
start_time = time.time()


def version():
    return os.getenv("APP_VERSION", "dev")


def hostname():
    return socket.gethostname()


def uptime():
    delta = time.time() - start_time
    if delta < 60:
        return f"{delta:.6f}s"
    minutes, seconds = divmod(delta, 60)
    if minutes < 60:
        return f"{int(minutes)}m{seconds:.3f}s"
    hours, minutes = divmod(minutes, 60)
    return f"{int(hours)}h{int(minutes)}m{seconds:.3f}s"


def index_html():
    return r"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Demo App</title>
<style>
  * { margin: 0; padding: 0; box-sizing: border-box; }
  body {
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    color: #e0e0e0;
    min-height: 100vh;
    display: flex;
    flex-direction: column;
    align-items: center;
    background: #0a0a0a;
  }
  .hero {
    width: 100%;
    height: 180px;
    background: url('/static/el_capitan.png') center/contain no-repeat;
    background-color: #0a0a0a;
    position: relative;
    margin-top: 1rem;
  }
  .hero::after {
    content: '';
    position: absolute;
    bottom: 0;
    left: 0;
    right: 0;
    height: 60px;
    background: linear-gradient(transparent, #0a0a0a);
  }
  .container {
    max-width: 720px;
    width: 100%;
    padding: 2rem;
    margin-top: -2rem;
    position: relative;
    z-index: 1;
  }
  h1 {
    font-size: 2.5rem;
    font-weight: 700;
    margin-bottom: 0.25rem;
    background: linear-gradient(135deg, #00d4aa, #0099ff);
    -webkit-background-clip: text;
    -webkit-text-fill-color: transparent;
  }
  .subtitle {
    font-size: 1rem;
    color: #888;
    margin-bottom: 2rem;
  }
  .card {
    background: #161616;
    border: 1px solid #2a2a2a;
    border-radius: 12px;
    padding: 1.5rem;
    margin-bottom: 1rem;
  }
  .card h2 {
    font-size: 0.85rem;
    text-transform: uppercase;
    letter-spacing: 0.05em;
    color: #666;
    margin-bottom: 1rem;
  }
  .metrics {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 1rem;
  }
  .metric {
    text-align: center;
  }
  .metric .value {
    font-size: 1.5rem;
    font-weight: 700;
    color: #00d4aa;
  }
  .metric .label {
    font-size: 0.75rem;
    color: #666;
    margin-top: 0.25rem;
  }
  .endpoints {
    list-style: none;
  }
  .endpoints li {
    padding: 0.75rem 0;
    border-bottom: 1px solid #2a2a2a;
    display: flex;
    justify-content: space-between;
    align-items: center;
  }
  .endpoints li:last-child { border-bottom: none; }
  .endpoints a {
    color: #0099ff;
    text-decoration: none;
    font-family: "SF Mono", Menlo, monospace;
    font-size: 0.9rem;
  }
  .endpoints a:hover { text-decoration: underline; }
  .endpoints .desc { color: #888; font-size: 0.85rem; }
  .badge {
    display: inline-block;
    background: linear-gradient(135deg, #00d4aa22, #0099ff22);
    border: 1px solid #00d4aa44;
    border-radius: 6px;
    padding: 0.25rem 0.75rem;
    font-size: 0.8rem;
    color: #00d4aa;
    font-weight: 500;
  }
  footer {
    margin-top: 2rem;
    padding: 1rem;
    color: #444;
    font-size: 0.8rem;
    text-align: center;
  }
  footer a { color: #666; }
</style>
</head>
<body>
<div class="hero"></div>
<div class="container">
  <h1>Demo App</h1>
  <p class="subtitle">Deployed by Harness &mdash; version <span class="badge">""" + version() + r"""</span></p>

  <div class="card">
    <h2>Deployment Info</h2>
    <div class="metrics">
      <div class="metric">
        <div class="value">""" + version() + r"""</div>
        <div class="label">Version</div>
      </div>
      <div class="metric">
        <div class="value">""" + hostname() + r"""</div>
        <div class="label">Pod</div>
      </div>
      <div class="metric">
        <div class="value" id="uptime">--</div>
        <div class="label">Uptime</div>
      </div>
    </div>
  </div>

  <div class="card">
    <h2>API Endpoints</h2>
    <ul class="endpoints">
      <li>
        <a href="/health">/health</a>
        <span class="desc">Liveness &amp; readiness probe</span>
      </li>
      <li>
        <a href="/version">/version</a>
        <span class="desc">Version + hostname JSON</span>
      </li>
    </ul>
  </div>

  <footer>
    Built with <a href="https://harness.io">Harness</a> CI/CD
  </footer>
</div>
<script>
async function updateUptime() {
  try {
    const r = await fetch('/health');
    const d = await r.json();
    document.getElementById('uptime').textContent = d.uptime.replace(/(\d+\.\d{2})\d+/, '$1');
  } catch(e) {}
}
updateUptime();
setInterval(updateUptime, 5000);
</script>
</body>
</html>"""


@app.route("/")
def index():
    return Response(index_html(), mimetype="text/html")


@app.route("/health")
def health():
    return jsonify({
        "status": "healthy",
        "uptime": uptime(),
    })


@app.route("/version")
def get_version_endpoint():
    return jsonify({
        "version": version(),
        "hostname": hostname(),
    })


if __name__ == "__main__":
    port = int(os.getenv("PORT", "8080"))
    app.run(host="0.0.0.0", port=port)
