import pytest
from app import app


@pytest.fixture
def client():
    app.config["TESTING"] = True
    with app.test_client() as client:
        yield client


def test_health(client):
    response = client.get("/health")
    assert response.status_code == 200
    data = response.get_json()
    assert data["status"] == "healthy"
    assert "uptime" in data


def test_version(client, monkeypatch):
    monkeypatch.setenv("APP_VERSION", "1.2.3")
    response = client.get("/version")
    assert response.status_code == 200
    data = response.get_json()
    assert data["version"] == "1.2.3"
    assert "hostname" in data


def test_index(client):
    response = client.get("/")
    assert response.status_code == 200
    assert "text/html" in response.content_type
