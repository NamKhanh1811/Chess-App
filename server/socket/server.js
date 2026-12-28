const fs = require('fs');
const path = require('path');
const express = require('express');
const http = require('http');
const https = require('https');
const { Server } = require('socket.io');
const jwt = require('jsonwebtoken');
const { ChessEngine } = require('./ChessEngine');

console.log(`Đang khởi động socket server (Node ${process.version})...`);

const app = express();
const server = http.createServer(app);

app.get(['/', '/health'], (req, res) => res.json({ status: 'ok' }));
app.get('/version', (req, res) => res.json({ commit: (process.env.RENDER_GIT_COMMIT || 'local').slice(0, 7), node: process.version }));

const io = new Server(server, {
  cors: { origin: "http://localhost:3000", credentials: true },
  pingInterval: 10000,
  pingTimeout: 10000
});

loadEnvFile(path.join(__dirname, '..', '.env'));
loadEnvFile(path.join(__dirname, '.env'));

const JWT_SECRET = process.env.JWT_SECRET;
const INTERNAL_API_KEY = process.env.INTERNAL_API_KEY;
const BACKEND_URL = (process.env.BACKEND_URL || 'http://localhost:8080').replace(/\/+$/, '');
if (!JWT_SECRET || !INTERNAL_API_KEY) {
  console.error('Thiếu JWT_SECRET hoặc INTERNAL_API_KEY (xem server/.env.example)');
  process.exit(1);
}
const TIME_CONTROL_MS = Number(process.env.TIME_CONTROL_MS) || 10 * 60 * 1000;
const ALLOWED_MINUTES = [3, 5, 10];
const RECONNECT_GRACE_MS = Number(process.env.RECONNECT_GRACE_MS) || 30 * 1000;

const rooms = {};

io.use((socket, next) => {
  try {
    const token = socket.handshake.auth && socket.handshake.auth.token;
    if (!token) return next(new Error('No token'));
    const decoded = jwt.verify(String(token), JWT_SECRET);
    socket.data.user = decoded.sub || decoded.userId || null;
    return next();
  } catch (err) {
    return next(new Error('Invalid token'));
  }
});

const sameName = (a, b) => String(a).toLowerCase() === String(b).toLowerCase();
const opposite = (color) => (color === 'w' ? 'b' : 'w');
const userOf = (room, color) => room.players.find(p => p.color === color)?.user;

const isCoord = (v) => v != null && typeof v === 'object' && Number.isInteger(v.r) && Number.isInteger(v.c);

function parseJoinOptions(data) {
  const minutes = Number(data && data.minutes);
  const timeControl = ALLOWED_MINUTES.includes(minutes) ? minutes * 60 * 1000 : TIME_CONTROL_MS;
  const raw = data && typeof data.friend === 'string' ? data.friend.trim() : '';
  const friend = raw ? raw.slice(0, 50) : null;
  return { timeControl, friend };
}

function newRoom(id, timeControl = TIME_CONTROL_MS, invite = null) {
  return {
    id, engine: new ChessEngine(), players: [], createdAt: Date.now(), timeControl, invite,
    status: 'waiting', clock: { w: timeControl, b: timeControl },
    turnStartedAt: null, timer: null, drawOfferBy: null, rematchBy: null, lastMove: null
  };
}

function clockColor(room) {
  return room.engine.pendingPromotion ? room.engine.promotionColor : room.engine.getTurn();
}

const isSquare = (sq) => !!sq && Number.isInteger(sq.r) && Number.isInteger(sq.c)
  && sq.r >= 0 && sq.r < 8 && sq.c >= 0 && sq.c < 8;

function remainingClock(room) {
  const clock = { ...room.clock };
  if (room.status === 'playing' && room.turnStartedAt) {
    const turn = clockColor(room);
    clock[turn] = Math.max(0, clock[turn] - (Date.now() - room.turnStartedAt));
  }
  return clock;
}

function scheduleTimeout(room) {
  clearTimeout(room.timer);
  if (room.status !== 'playing') return;
  const turn = clockColor(room);
  room.timer = setTimeout(() => endGame(room, opposite(turn), 'timeout'), remainingClock(room)[turn]);
}

function startRoom(room) {
  room.status = 'playing';
  room.whiteUser = userOf(room, 'w');
  room.blackUser = userOf(room, 'b');
  room.turnStartedAt = Date.now();
  scheduleTimeout(room);
  io.to(room.id).emit('bothPlayersJoined', {
    whiteUsername: room.whiteUser,
    blackUsername: room.blackUser,
    clock: room.clock,
    timeControl: room.timeControl
  });
}

function loadEnvFile(file) {
  if (!fs.existsSync(file)) return;
  for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
    const m = line.match(/^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*?)\s*$/);
    if (m && process.env[m[1]] === undefined) process.env[m[1]] = m[2];
  }
}

function callBackend(pathname, body, timeoutMs = 90000) {
  return new Promise((resolve, reject) => {
    const url = new URL(BACKEND_URL + pathname);
    const data = body == null ? null : JSON.stringify(body);
    const headers = { 'X-Internal-Key': INTERNAL_API_KEY };
    if (data != null) {
      headers['Content-Type'] = 'application/json';
      headers['Content-Length'] = Buffer.byteLength(data);
    }
    const req = (url.protocol === 'https:' ? https : http).request(url, {
      method: data == null ? 'GET' : 'POST',
      headers,
      timeout: timeoutMs
    }, (res) => {
      let text = '';
      res.on('data', chunk => (text += chunk));
      res.on('end', () => {
        if (res.statusCode < 200 || res.statusCode >= 300) return reject(new Error('HTTP ' + res.statusCode));
        try { resolve(text ? JSON.parse(text) : {}); } catch (e) { resolve({}); }
      });
    });
    req.on('timeout', () => req.destroy(new Error('timeout')));
    req.on('error', reject);
    req.end(data == null ? undefined : data);
  });
}

const sleep = (ms) => new Promise(r => setTimeout(r, ms));

async function saveMatchResult(white, black, result, reason, moves) {
  const body = { whiteUsername: white, blackUsername: black, result, reason, moves };
  let lastErr;
  for (let attempt = 1; attempt <= 3; attempt++) {
    try {
      const saved = await callBackend('/api/match/result', body);
      return {
        saved: true,
        whiteEloBefore: saved.whiteEloBefore, whiteEloAfter: saved.whiteEloAfter,
        blackEloBefore: saved.blackEloBefore, blackEloAfter: saved.blackEloAfter
      };
    } catch (err) {
      lastErr = err;
      if (/^HTTP 4/.test(err.message)) break;
      if (attempt < 3) await sleep(5000 * attempt);
    }
  }
  console.error('Không lưu được kết quả trận:', lastErr && lastErr.message);
  return { saved: false };
}

setInterval(() => {
  if (Object.values(rooms).some(r => r.status === 'playing')) {
    callBackend('/api/health', null, 60000).catch(() => {});
  }
}, 10 * 60 * 1000).unref();

function endGame(room, winnerColor, reason) {
  if (room.status === 'ended') return;
  room.clock = remainingClock(room);
  room.status = 'ended';
  room.drawOfferBy = null;
  room.rematchBy = null;
  clearTimeout(room.timer);
  room.players.forEach(p => clearTimeout(p.graceTimer));

  const winnerName = winnerColor === 'w' ? 'White' : winnerColor === 'b' ? 'Black' : 'Draw';
  const matchResult = winnerColor === 'w' ? 'WHITE_WIN' : winnerColor === 'b' ? 'BLACK_WIN' : 'DRAW';

  io.to(room.id).emit('game_over', {
    result: { winner: winnerName, message: winnerColor ? `${winnerName} wins` : 'Draw' },
    reason
  });
  const white = room.whiteUser, black = room.blackUser;
  saveMatchResult(white, black, matchResult, reason, room.engine.uciMoves.join(' ')).then(saveInfo => {
    io.to(room.id).emit('match_result', {
      winner: matchResult,
      winnerCode: matchResult,
      whiteUsername: white,
      blackUsername: black,
      reason,
      ...saveInfo
    });
  });
}

function removePlayer(room, player) {
  clearTimeout(player.graceTimer);
  room.players = room.players.filter(p => p !== player);
  io.to(room.id).emit('opponentLeft', { id: player.id });
  if (room.status === 'waiting' || !room.players.some(p => p.connected)) {
    clearTimeout(room.timer);
    room.players.forEach(p => clearTimeout(p.graceTimer));
    delete rooms[room.id];
  }
}

function leaveRoom(socket) {
  const room = rooms[socket.data.roomId];
  socket.data.roomId = null;
  if (!room) return;
  socket.leave(room.id);
  const player = room.players.find(p => p.id === socket.id);
  if (!player) return;
  if (room.status === 'playing') endGame(room, opposite(player.color), 'abandon');
  removePlayer(room, player);
}

function dropConnection(socket) {
  const room = rooms[socket.data.roomId];
  socket.data.roomId = null;
  if (!room) return;
  const player = room.players.find(p => p.id === socket.id);
  if (!player) return;
  if (room.status !== 'playing') return removePlayer(room, player);

  player.connected = false;
  player.id = null;
  room.drawOfferBy = null;
  io.to(room.id).emit('opponent_disconnected', { graceMs: RECONNECT_GRACE_MS });
  player.graceTimer = setTimeout(() => {
    endGame(room, opposite(player.color), 'abandon');
    removePlayer(room, player);
  }, RECONNECT_GRACE_MS);
}

function findResumableRoom(socket) {
  return Object.values(rooms).find(r =>
    r.status === 'playing' && r.players.some(p => p.user === socket.data.user && p.id !== socket.id));
}

function resume(socket, room) {
  const player = room.players.find(p => p.user === socket.data.user && p.id !== socket.id);
  if (player.connected) {
    const old = io.sockets.sockets.get(player.id);
    if (old) {
      old.data.roomId = null;
      old.leave(room.id);
      old.disconnect(true);
    }
  }
  clearTimeout(player.graceTimer);
  player.connected = true;
  player.id = socket.id;
  socket.join(room.id);
  socket.data.roomId = room.id;
  socket.data.color = player.color;
  socket.emit('playerColor', player.color);
  socket.emit('resume_game', {
    color: player.color,
    board: room.engine.getBoard(),
    turn: room.engine.getTurn(),
    clock: remainingClock(room),
    whiteUsername: room.whiteUser,
    blackUsername: room.blackUser,
    moves: room.engine.moveHistory,
    whiteLost: room.engine.whiteLost,
    blackLost: room.engine.blackLost,
    lastMove: room.lastMove
  });
  if (room.engine.pendingPromotion && room.engine.promotionColor === player.color) {
    socket.emit('promotion_required', {
      pos: room.engine.pendingPromotion, color: player.color, board: room.engine.getBoard()
    });
  }
  socket.to(room.id).emit('opponent_reconnected');
}

io.on('connection', (socket) => {
  console.log('Connected', socket.id, socket.data.user);

  socket.use((packet, next) => {
    if (packet[1] === null || typeof packet[1] !== 'object') packet[1] = {};
    next();
  });

  function findWaitingRoom(timeControl, friend) {
    const me = socket.data.user;
    return Object.values(rooms).find(r => {
      if (r.status !== 'waiting' || r.players.length !== 1 || r.players[0].user === me) return false;
      if (friend) return r.invite != null && sameName(r.invite, me) && sameName(r.players[0].user, friend);
      return r.invite == null && r.timeControl === timeControl;
    });
  }

  function myRoom() {
    return rooms[socket.data.roomId];
  }

  socket.on('joinGame', (data) => {
    if (socket.data.roomId) leaveRoom(socket);

    const resumable = findResumableRoom(socket);
    if (resumable) return resume(socket, resumable);

    const { timeControl, friend } = parseJoinOptions(data);
    if (friend && sameName(friend, socket.data.user)) {
      return socket.emit('join_error', { message: 'Không thể tự thách đấu chính mình' });
    }

    let room = findWaitingRoom(timeControl, friend);
    if (!room) {
      room = newRoom(`room_${socket.id}_${Date.now()}`, timeControl, friend);
      rooms[room.id] = room;
    }

    const color = room.players.length === 0 ? 'w' : 'b';
    room.players.push({ id: socket.id, color, user: socket.data.user, connected: true, graceTimer: null });
    socket.join(room.id);
    socket.data.roomId = room.id;
    socket.data.color = color;

    socket.emit('playerColor', color);

    socket.emit('startGame', { board: room.engine.getBoard(), turn: room.engine.getTurn(), clock: room.clock });

    if (room.players.length === 2) {
      startRoom(room);
    } else {
      socket.emit('waitingForOpponent', { friend: room.invite, timeControl: room.timeControl });
    }
  });

  socket.on('rejoin_game', () => {
    const room = findResumableRoom(socket);
    if (room) resume(socket, room);
    else socket.emit('rejoin_failed');
  });

  socket.on('get_valid_moves', (data) => {
    if (!isCoord(data)) return;
    const { r, c } = data;
    const room = myRoom();
    if (!room || room.status !== 'playing') return;
    if (!isSquare({ r, c })) return;
    const piece = room.engine.board[r][c];
    if (!piece || piece === "__") return;
    const moves = room.engine.getMoves(piece, r, c).map(([r, c]) => ({ r, c }));
    socket.emit('valid_moves', { moves });
  });

  socket.on('req_move', (data) => {
    if (!data || !isCoord(data.from) || !isCoord(data.to)) {
      return socket.emit('invalidMove', { reason: 'Invalid payload' });
    }
    const { from, to } = data;
    const roomId = socket.data.roomId;
    const color = socket.data.color;
    const room = rooms[roomId];
    if (!room) return socket.emit('error', { message: 'Not in room' });
    if (room.status !== 'playing') return socket.emit('invalidMove', { reason: 'Game is not in progress' });
    if (room.engine.getTurn() !== color) return socket.emit('invalidMove', { reason: 'Not your turn' });
    if (!isSquare(from) || !isSquare(to)) return socket.emit('invalidMove', { from, to });
    if (room.engine.board[from.r][from.c][0] !== color) return socket.emit('invalidMove', { reason: 'Not your piece' });

    if (remainingClock(room)[color] <= 0) return endGame(room, opposite(color), 'timeout');

    const result = room.engine.movePiece(from.r, from.c, to.r, to.c);
    if (!result.valid) return socket.emit('invalidMove', { from, to });

    room.clock[color] = Math.max(0, room.clock[color] - (Date.now() - room.turnStartedAt));
    room.turnStartedAt = Date.now();
    room.drawOfferBy = null;
    room.lastMove = { from, to };

    io.to(roomId).emit('move_broadcast', {
      from, to, result, board: room.engine.getBoard(), turn: room.engine.getTurn(), clock: room.clock
    });

    if (result.promotion) {
      io.to(socket.id).emit('promotion_required', {
        pos: result.promotionPos,
        color: room.engine.promotionColor,
        board: room.engine.getBoard(),
        notation: result.notation
      });
    }

    if (result.gameOver) {
      const w = result.gameOver.winner;
      endGame(room, w === 'White' ? 'w' : w === 'Black' ? 'b' : null, result.gameOver.reason);
    } else {
      scheduleTimeout(room);
    }
  });

  socket.on('promote', (data) => {
    if (!data || typeof data.piece !== 'string') return socket.emit('error', { message: 'Promotion failed' });
    const { piece } = data;
    const roomId = socket.data.roomId;
    const room = rooms[roomId];
    if (!room) return socket.emit('error', { message: 'Not in room' });

    if (room.status !== 'playing' || room.engine.promotionColor !== socket.data.color) {
      return socket.emit('error', { message: 'Promotion failed' });
    }
    const promoPos = room.engine.pendingPromotion;
    const ok = room.engine.promote(piece);
    if (!ok) return socket.emit('error', { message: 'Promotion failed' });

    const color = socket.data.color;
    room.clock[color] = Math.max(0, room.clock[color] - (Date.now() - room.turnStartedAt));
    room.turnStartedAt = Date.now();

    io.to(roomId).emit('promotion_done', {
      pos: promoPos, piece, board: room.engine.getBoard(), turn: room.engine.getTurn(), clock: room.clock
    });

    const over = room.engine.gameOver;
    if (over) endGame(room, over.winner === 'White' ? 'w' : over.winner === 'Black' ? 'b' : null, over.reason);
    else scheduleTimeout(room);
  });

  socket.on('resign', () => {
    const room = myRoom();
    if (!room || room.status !== 'playing') return;
    endGame(room, opposite(socket.data.color), 'resign');
  });

  socket.on('offer_draw', () => {
    const room = myRoom();
    if (!room || room.status !== 'playing' || room.drawOfferBy) return;
    room.drawOfferBy = socket.data.color;
    socket.to(room.id).emit('draw_offered', { by: socket.data.color });
  });

  socket.on('respond_draw', (data) => {
    const room = myRoom();
    if (!room || room.status !== 'playing') return;
    if (!room.drawOfferBy || room.drawOfferBy === socket.data.color) return;
    if (data && data.accept) {
      endGame(room, null, 'draw');
    } else {
      room.drawOfferBy = null;
      socket.to(room.id).emit('draw_declined');
    }
  });

  socket.on('offer_rematch', () => {
    const room = myRoom();
    if (!room || room.status !== 'ended') return;
    if (room.players.length < 2 || room.players.some(p => !p.connected)) return socket.emit('rematch_unavailable');
    if (room.rematchBy) return;
    room.rematchBy = socket.data.color;
    socket.to(room.id).emit('rematch_offered');
  });

  socket.on('respond_rematch', (data) => {
    const room = myRoom();
    if (!room || room.status !== 'ended') return;
    if (!room.rematchBy || room.rematchBy === socket.data.color) return;
    if (!(data && data.accept)) {
      room.rematchBy = null;
      socket.to(room.id).emit('rematch_declined');
      return;
    }
    room.engine = new ChessEngine();
    room.clock = { w: room.timeControl, b: room.timeControl };
    room.lastMove = null;
    room.rematchBy = null;
    for (const p of room.players) {
      p.color = opposite(p.color);
      const s = io.sockets.sockets.get(p.id);
      if (s) {
        s.data.color = p.color;
        s.emit('playerColor', p.color);
        s.emit('startGame', { board: room.engine.getBoard(), turn: room.engine.getTurn(), clock: room.clock });
      }
    }
    startRoom(room);
  });

  socket.on('disconnect', (reason) => {
    console.log('Disconnected', socket.id, reason);
    if (reason === 'client namespace disconnect' || reason === 'server namespace disconnect') leaveRoom(socket);
    else dropConnection(socket);
  });
});

const PORT = process.env.PORT ? Number(process.env.PORT) : 3001;
server.listen(PORT, '0.0.0.0', () => console.log(`Server listening ${PORT}`));
