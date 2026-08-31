const { test, describe, before, after } = require('node:test');
const assert = require('node:assert');
const app = require('./app');

describe('App tests', () => {
  let server;
  let baseUrl;

  before((_, done) => {
    server = app.listen(0, () => {
      const port = server.address().port;
      baseUrl = `http://127.0.0.1:${port}`;
      done();
    });
  });

  after((_, done) => {
    server.close(done);
  });

  test('GET / returns 200 with text/html content-type', async () => {
    const res = await fetch(`${baseUrl}/`);
    assert.strictEqual(res.status, 200);
    assert.match(res.headers.get('content-type'), /text\/html/);
    const body = await res.text();
    assert.match(body, /<!DOCTYPE html>/);
    assert.match(body, /Demo App/);
  });

  test('GET /health returns 200 and healthy status JSON', async () => {
    const res = await fetch(`${baseUrl}/health`);
    assert.strictEqual(res.status, 200);
    assert.match(res.headers.get('content-type'), /application\/json/);
    const data = await res.json();
    assert.strictEqual(data.status, 'healthy');
    assert.ok(data.uptime);
  });

  test('GET /version returns 200 and JSON with version and hostname', async () => {
    const res = await fetch(`${baseUrl}/version`);
    assert.strictEqual(res.status, 200);
    assert.match(res.headers.get('content-type'), /application\/json/);
    const data = await res.json();
    assert.strictEqual(data.version, 'dev');
    assert.ok(data.hostname);
  });
});
