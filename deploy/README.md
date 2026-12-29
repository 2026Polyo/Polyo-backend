# 서버 배포 (AWS Lightsail)

서울 리전의 Lightsail 서버 `polyo-server`(Ubuntu 24.04, 2GB) 한 대에서 Docker Compose로 실행합니다.

| 컨테이너 | 역할 |
| --- | --- |
| `caddy` | 80/443 포트. HTTPS 인증서 발급·갱신, `app`으로 전달 (WebSocket 포함) |
| `app` | Spring Boot 서버. 외부에 직접 공개하지 않음 |
| `postgres` | PostgreSQL 17. 외부에 공개하지 않음. 데이터는 `polyo_postgres_data` 볼륨 |

저장소는 서버의 `/opt/polyo`에 있고, 비밀값은 서버의 `/opt/polyo/deploy/.env`에만 있습니다(항목은 `.env.example` 참고).

## 접속

22번 포트는 AWS 브라우저 셸에만 열려 있습니다. Lightsail 콘솔 → `polyo-server` → **SSH를 사용하여 연결**.

## 새 버전 배포

```bash
cd /opt/polyo
sudo git fetch origin && sudo git reset --hard origin/develop
cd deploy && sudo docker compose up -d --build
```

게임 상태는 서버 메모리에만 있어, 배포하면 진행 중인 게임이 사라집니다.

## 프론트엔드 연결 (Vercel)

1. Vercel 환경변수 `VITE_API_BASE_URL`에 서버 주소(`https://...`, 끝에 `/` 없이)를 넣고 다시 배포합니다. WebSocket도 이 주소로 `wss://` 연결합니다.
2. 서버 `.env`의 `CORS_ALLOWED_ORIGINS`에 Vercel 주소를 넣고 `sudo docker compose up -d`를 실행합니다.

## 자주 쓰는 명령 (`/opt/polyo/deploy`에서)

| 할 일 | 명령 |
| --- | --- |
| 상태 | `sudo docker compose ps` |
| 서버 로그 | `sudo docker compose logs -f app` |
| DB 백업 | `sudo docker compose exec -T postgres pg_dump -U polyo polyo \| gzip > ~/polyo-$(date +%F).sql.gz` |

`docker compose down -v`는 DB 데이터를 삭제하므로 쓰지 않습니다.
