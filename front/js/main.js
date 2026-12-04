// import { color, ld } from './background.js';
// import { lab } from './location.js';
import { lab1, historyLv } from './user/lab1.js';
import { auth } from './editor/auth.js';
// import { login } from './login.js';
// import { register } from './register.js';
import { batch } from './user/file.js';
import { HistoryWebSocket } from './history/history-websocket.js';

document.addEventListener("DOMContentLoaded", () => {
  // initIfExists("login", login);
  // initIfExists("register", register);
  // initIfExists("confirmPassword", register);
  // initIfExists("lab1", lab);
  initIfExists("areaForm", auth);
  // initIfExists("color", ld);
  // initIfExists("palette-toggle", color);
  initIfExists("form-lab1", lab1);
  initIfExists("history", historyLv);
  initIfExists("file", batch);

  if (document.getElementById("history") || document.getElementById("form-lab1")) {
    HistoryWebSocket.connect();
  }
});

function initIfExists(id, callback) {
  if (document.getElementById(id)) {
    callback();
  }
}
