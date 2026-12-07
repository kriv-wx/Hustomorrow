from fastapi.testclient import TestClient

from app.main import app


client = TestClient(app)


def test_root_returns_docs_and_health_links() -> None:
    response = client.get("/")

    assert response.status_code == 200
    assert response.json()["docs"] == "/docs"
    assert response.json()["health"] == "/api/v1/health"


def test_health_returns_service_metadata() -> None:
    response = client.get("/api/v1/health")

    assert response.status_code == 200
    assert response.json() == {
        "status": "ok",
        "service": "Hustomorrow API",
        "environment": "development",
    }
