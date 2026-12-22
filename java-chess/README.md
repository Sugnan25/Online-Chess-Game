# Chess Arena — Java Spring Boot Backend

This is the complete **Java 17 + Spring Boot 3.4** version of Chess Arena, including:

- Pure Java FIDE-compliant chess rules engine (castling, en passant, promotion, check/checkmate, stalemate, insufficient material, threefold repetition, 50-move rule, SAN notation, FEN import/export, undo stack).
- Fast Negamax + Alpha-Beta AI engine with opening book and piece-square tables (`Beginner 800`, `Intermediate 1400`, `Master 2000`).
- Real-time multiplayer rooms with 4-digit codes and Server-Sent Events (SSE) push updates + 20-second keepalive pings.
- Accounts with salted SHA-256 password hashing, 6-digit verification flow, real friends & notifications, challenges, and live room chat.
- Exact same web UI served directly from `src/main/resources/static/`.

## Project Structure

```
java-chess/
├── pom.xml
├── .vscode/
│   ├── launch.json        # Press F5 in VS Code to run Spring Boot
│   └── tasks.json         # Maven run/test/package tasks
└── src/
    ├── main/
    │   ├── java/com/chessarena/
    │   │   ├── ChessArenaApplication.java
    │   │   ├── config/
    │   │   │   └── WebConfig.java
    │   │   ├── chess/
    │   │   │   ├── Color.java
    │   │   │   ├── PieceType.java
    │   │   │   ├── Piece.java
    │   │   │   ├── Move.java
    │   │   │   ├── ChessBoard.java
    │   │   │   └── ChessEngine.java
    │   │   ├── model/
    │   │   │   ├── Level.java
    │   │   │   ├── UserAccount.java
    │   │   │   ├── FriendRequest.java
    │   │   │   ├── ChatMessage.java
    │   │   │   ├── Reaction.java
    │   │   │   ├── PlayerSession.java
    │   │   │   ├── SinglePlayerState.java
    │   │   │   └── GameRoom.java
    │   │   ├── service/
    │   │   │   ├── SessionService.java
    │   │   │   ├── AuthService.java
    │   │   │   ├── SocialService.java
    │   │   │   ├── ChatService.java
    │   │   │   └── GameService.java
    │   │   └── controller/
    │   │       ├── GameController.java
    │   │       ├── AuthController.java
    │   │       ├── SocialController.java
    │   │       ├── ChatController.java
    │   │       └── SpaController.java
    │   └── resources/
    │       ├── application.properties
    │       └── static/    # Web UI (index.html, css/, js/)
    └── test/
        └── java/com/chessarena/chess/
            └── ChessBoardTest.java
```

## Prerequisites

- **JDK 17 or newer** (`java -version`)
- **Apache Maven 3.9+** (`mvn -version`)
- **VS Code** with:
  - *Extension Pack for Java* (`vscjava.vscode-java-pack`)
  - *Spring Boot Extension Pack* (`vmware.vscode-boot-dev-pack`)

## How to Run in VS Code (Standalone Java Spring Boot)

1. Open the **`java-chess/`** folder in VS Code (`File → Open Folder... → java-chess`).
2. Wait a few seconds for Maven to download dependencies automatically.
3. Press **`F5`** (or run `mvn spring-boot:run` in the VS Code terminal).
4. Open **`http://localhost:8080`** in your browser.
   - To play with a friend on the same Wi-Fi, share `http://<your-local-ip>:8080` and the 4-digit room code (or QR/invite link).

## How to Run Combined (Node.js Frontend Server + Java Spring Boot Backend)

1. **Terminal 1 — Start Java Spring Boot on port 8080:**
   ```bash
   cd java-chess
   mvn spring-boot:run
   ```
2. **Terminal 2 — Start Node.js on port 3000 proxying `/api/*` to Java:**
   - macOS / Linux:
     ```bash
     JAVA_BACKEND_URL=http://localhost:8080 npm run dev
     ```
   - Windows (PowerShell):
     ```powershell
     $env:JAVA_BACKEND_URL="http://localhost:8080"; npm run dev
     ```
3. Open **`http://localhost:3000`**. All gameplay, AI moves, multiplayer rooms, SSE live updates, chat, auth, and friends now execute inside the Java Spring Boot backend!

## Run Tests

```bash
cd java-chess
mvn test
```

## Build Standalone Executable JAR

```bash
cd java-chess
mvn clean package -DskipTests
java -jar target/chess-arena.jar
```
