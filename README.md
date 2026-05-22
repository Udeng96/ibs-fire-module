# KAIST GIS 통합관제 플랫폼 — 🔥 화재 이벤트 수집 모듈

> **한 줄 소개**  
> 외부 화재 감지 시스템과 **TCP 소켓**으로 연결해 화재 이벤트를 실시간으로 수신·파싱·저장하고, **WebSocket으로 메인 관제 화면에 push**하는 백엔드 모듈입니다.

---

## 🏛️ 전체 시스템 구성

이 저장소는 **KAIST GIS 통합관제 플랫폼**을 구성하는 여러 저장소 중 **화재 이벤트 수집 모듈**입니다. 클릭하면 다른 모듈 저장소로 이동합니다.

| 모듈 | 역할 | 저장소 |
|---|---|---|
| 🖥️ GIS 메인 (대시보드 + 백엔드) | 관제 화면 + 시설·이벤트·순찰 API | [kaist-gis-campus](https://github.com/Udeng96/kaist-gis-campus) |
| 🔥 **화재 이벤트 수집 모듈 (이 저장소)** | 외부 화재 시스템과 TCP 연동 | **ibs-fire-module** *(현재)* |
| 💨 가스 이벤트 수집 모듈 | 외부 가스 DB에서 polling | [gasModule](https://github.com/Udeng96/gasModule) |
| 🔆 불꽃 감지 모듈 | _(추가 예정)_ | _(추가 예정)_ |

### 시스템 아키텍처 안에서 이 모듈의 위치

```
                ┌──────────────────────┐
                │   외부 화재 시스템      │
                │    (TCP 서버)        │
                └──────────┬───────────┘
                           │ TCP 패킷
                           ▼
   ┌───────────────────────────────────────────────┐
   │  🔥  화재 이벤트 수집 모듈 (이 저장소)              │
   │                                               │
   │   ① TCP 클라이언트로 외부 서버 연결              │
   │   ② 수신한 패킷을 파싱해서 화재 이벤트로 변환       │
   │   ③ PostgreSQL에 이벤트·로그 저장               │
   │   ④ WebSocket으로 메인 GIS에 실시간 push        │
   └───────────────────────────┬───────────────────┘
                               │ WebSocket
                               ▼
                ┌──────────────────────────┐
                │  🖥️  GIS 메인 (대시보드)    │
                │   → 지도에 화재 알림 표시    │
                └──────────────────────────┘
```

---

## 🎯 이 모듈이 하는 일

KAIST 캠퍼스 곳곳에 설치된 **화재 감지 시스템(외부 업체 시스템)에서 보내오는 이벤트를 받아 가공**한 뒤, 관제 화면에 즉시 알릴 수 있는 형태로 만들어주는 역할을 합니다.

구체적으로는:
- 외부 화재 시스템과 **TCP 소켓 연결**을 유지하면서 패킷을 수신
- 패킷을 **자체 정의한 메시지 형식**(FireEventMessage)으로 파싱
- 화재 이벤트와 이력을 **PostgreSQL에 저장**
- 처리된 이벤트를 **WebSocket으로 메인 GIS 화면에 push** → 운영자가 즉시 인지

---

## 🛠️ 주요 기능

- **TCP 클라이언트** — 외부 화재 시스템과 지속 연결, 끊어지면 자동 재연결
- **패킷 파서** — 외부 프로토콜의 raw 바이트를 의미 있는 화재 이벤트 객체로 변환
- **센서 캐시** — 자주 조회되는 센서 정보를 메모리에 캐싱하여 응답 속도 향상
- **이벤트 저장** — 화재 이벤트, 이벤트-CCTV 매핑, 이벤트 로그를 DB에 영속화
- **WebSocket Push** — 메인 GIS 백엔드/프론트로 새 이벤트 실시간 전달
- **TCP 시뮬레이터** — 외부 시스템 없이도 테스트할 수 있는 가짜 패킷 송신기

---

## 👤 담당 역할 (단독 개발)

- **외부 화재 시스템과의 TCP 프로토콜 연동 설계 및 구현**
- 패킷 파싱·이벤트 변환·DB 저장·WebSocket push까지 **전체 데이터 흐름 단독 구현**
- 외부 시스템 없이 개발·테스트 가능하도록 **TCP 시뮬레이터 구현**
- 전체 4개 저장소(메인 + 화재/가스/불꽃 모듈) 단독 개발

---

## 🧱 사용한 기술

| 영역 | 기술 |
|---|---|
| 언어/프레임워크 | **Java 17**, Spring Boot 2.7.18 |
| 라이브러리 | Spring Data JPA, Spring WebSocket, Lombok |
| 데이터베이스 | PostgreSQL |
| 외부 연동 | **TCP 소켓** (외부 화재 시스템) |
| 내부 통신 | **WebSocket** (메인 GIS로 이벤트 push) |
| 빌드 | Maven |

---

## 📂 전체 폴더 구조

```
ibs-fire-module/
├── src/main/java/com/eseict/ibsmodule/
│   ├── tcp/           ⭐ 외부 화재 시스템과 TCP 통신
│   │   ├── TcpEventClient.java        — TCP 클라이언트 (외부 서버 연결)
│   │   ├── TcpRunner.java             — TCP 시작/중지 라이프사이클
│   │   └── simul/
│   │       └── TcpEventSimulator.java — 외부 시스템 시뮬레이터 (테스트용)
│   │
│   ├── service/       ⭐ 패킷 파싱 + 이벤트 처리
│   │   ├── packet/    — 패킷 핸들러 (raw 바이트 처리)
│   │   ├── event/     — 이벤트 파서 (의미 있는 데이터로 변환)
│   │   └── stream/    — TCP·NMux 스트림 서비스
│   │
│   ├── data/
│   │   ├── vo/        — DB 엔티티 (FireSensor, Event, FireLog, Cctv, Building 등)
│   │   ├── dto/       — 메시지 객체 (FireEventMessage, RxState, EventType)
│   │   ├── repository/ — JPA Repository
│   │   └── cache/     — FireSensorCache (메모리 캐시)
│   │
│   ├── websocket/     ⭐ 메인 GIS로 이벤트 push
│   │   ├── WebSocket.java
│   │   └── WebSocketHandler.java
│   │
│   ├── config/        — DB·WebSocket·API 상수 설정
│   ├── util/          — 공통 유틸
│   └── IbsModuleApplication.java
│
├── deploy/            — 배포 스크립트·설정
├── pom.xml            — Maven 의존성
└── README.md          — 이 문서
```

> ⭐ 표시: 코드를 처음 볼 때 가장 먼저 열어보면 좋은 곳

---

## 🗺️ 기능 → 코드 위치 매핑

**파일/폴더명을 클릭하면 GitHub에서 바로 해당 위치로 이동합니다.**

| 기능 | 어떤 역할을 하는지 | 핵심 파일 |
|---|---|---|
| **TCP 클라이언트** | 외부 화재 시스템 TCP 서버에 연결, 패킷 수신 | [TcpEventClient.java](src/main/java/com/eseict/ibsmodule/tcp/TcpEventClient.java) |
| TCP 라이프사이클 | 앱 시작/종료 시 TCP 연결 시작/정리 | [TcpRunner.java](src/main/java/com/eseict/ibsmodule/tcp/TcpRunner.java) |
| **TCP 시뮬레이터** | 외부 시스템 없이도 테스트할 수 있게 가짜 패킷 송신 | [TcpEventSimulator.java](src/main/java/com/eseict/ibsmodule/tcp/simul/TcpEventSimulator.java) |
| **패킷 핸들러** | 수신한 raw 바이트 패킷을 처리하는 진입점 | [service/packet/](src/main/java/com/eseict/ibsmodule/service/packet) |
| **이벤트 파서** | 패킷에서 의미 있는 화재 이벤트(센서·시간·유형 등)를 추출 | [service/event/](src/main/java/com/eseict/ibsmodule/service/event) |
| 스트림 서비스 | TCP·NMux 영상 스트림 관리 | [service/stream/](src/main/java/com/eseict/ibsmodule/service/stream) |
| **WebSocket Push** | 처리된 이벤트를 메인 GIS로 실시간 전송 | [websocket/WebSocketHandler.java](src/main/java/com/eseict/ibsmodule/websocket/WebSocketHandler.java) |
| **센서 캐시** | 자주 쓰는 센서 정보를 메모리에 캐싱 | [data/cache/FireSensorCache.java](src/main/java/com/eseict/ibsmodule/data/cache/FireSensorCache.java) |
| 이벤트 메시지 형식 | 외부 패킷을 변환할 표준 메시지 객체 | [data/dto/FireEventMessage.java](src/main/java/com/eseict/ibsmodule/data/dto/FireEventMessage.java) |
| DB 엔티티 | 화재 이벤트·센서·로그·건물·CCTV 엔티티 | [data/vo/](src/main/java/com/eseict/ibsmodule/data/vo) |
| DB 접근 (JPA) | Event·FireSensor·FireLog·Cctv·Building Repository | [data/repository/](src/main/java/com/eseict/ibsmodule/data/repository) |
| DB·WebSocket 설정 | 데이터소스, WebSocket 엔드포인트 설정 | [config/](src/main/java/com/eseict/ibsmodule/config) |

---

## 🔍 처음 코드를 보는 분께 — 추천 탐색 순서

1. **[IbsModuleApplication.java](src/main/java/com/eseict/ibsmodule/IbsModuleApplication.java)** — Spring Boot 진입점
2. **[TcpRunner.java](src/main/java/com/eseict/ibsmodule/tcp/TcpRunner.java)** → **[TcpEventClient.java](src/main/java/com/eseict/ibsmodule/tcp/TcpEventClient.java)** — TCP 연결이 어떻게 시작되는지
3. **[service/packet/](src/main/java/com/eseict/ibsmodule/service/packet)** → **[service/event/](src/main/java/com/eseict/ibsmodule/service/event)** — 수신한 패킷이 어떻게 이벤트로 변환되는지
4. **[websocket/WebSocketHandler.java](src/main/java/com/eseict/ibsmodule/websocket/WebSocketHandler.java)** — 처리된 이벤트가 메인으로 어떻게 전달되는지
5. 메인에서 이 이벤트가 어떻게 화면에 표출되는지 궁금하면 → [kaist-gis-campus](https://github.com/Udeng96/kaist-gis-campus) 참고

---

## 🔗 관련 저장소

- 🖥️ [kaist-gis-campus](https://github.com/Udeng96/kaist-gis-campus) — 메인 GIS 대시보드 + 백엔드 (이 모듈이 push하는 곳)
- 💨 [gasModule](https://github.com/Udeng96/gasModule) — 가스 이벤트 수집 모듈 (자매 모듈)
- 🔆 불꽃 감지 모듈 _(추가 예정)_
