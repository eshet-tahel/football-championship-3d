// Appended to main.mjs at build time. No native interface is exposed.
window.footballBack = () => {
  if (dlg.open) { dlg.close(); return true; }
  if (playing) {
    if (el.breakMenu.hidden) pause();
    else $('back').click();
    return true;
  }
  if (room) { $('cancelRoom').click(); return true; }
  if (!$('onlinePanel').hidden) { setOnlinePanel(false); return true; }
  return false;
};
let sleeping = false;
window.footballSleep = () => {
  if (sleeping) return;
  sleeping = true;
  resetControls();
  if (playing && ['playing','stoppage'].includes(match.state)) pause();
  audioCtx?.suspend().catch(()=>{});
};
window.footballWake = () => {
  sleeping = false;
  room?.nudge();
};
document.addEventListener('visibilitychange', () => document.hidden ? footballSleep() : footballWake());
document.addEventListener('pointerdown', () => {
  if (!sleeping && soundOn && audioCtx?.state === 'suspended') audioCtx.resume().catch(()=>{});
}, true);
const disconnected = 'אין חיבור לרשת. משחק יחיד ואימון זמינים גם עכשיו.';
function connectionHint() {
  if (!room && !navigator.onLine) onlineStatus(disconnected);
  else if ($('roomStatus').textContent === disconnected) onlineStatus('החיבור חזר. אפשר להצטרף לחדר.');
}
for (const id of ['createRoom','joinRoom']) $(id).addEventListener('click', e => {
  if (!navigator.onLine) { e.stopImmediatePropagation(); connectionHint(); }
}, true);
window.addEventListener('online', connectionHint);
window.addEventListener('offline', connectionHint);
connectionHint();
// Allow pasting a full invitation even if Android opens HTTPS links in the browser.
$('roomCode').addEventListener('paste', e => {
  const link = e.clipboardData?.getData('text/plain')?.trim();
  if (!link) return;
  try {
    const u = new URL(link);
    if (u.origin !== location.origin || u.pathname !== '/' || !/^\?room=[A-Z2-9]{8}$/i.test(u.search)) return;
    e.preventDefault();
    $('roomCode').value = u.searchParams.get('room').toUpperCase();
  } catch {}
});
$('roomCode').placeholder = 'קוד או קישור';

// A WebView may report online despite a transport failure.
new MutationObserver(() => {
  const message = $('roomStatus').textContent;
  if (/Failed to fetch|Load failed|NetworkError|timed out|aborted/i.test(message))
    onlineStatus('החיבור לשרת לא הצליח. בדקו את הרשת ונסו שוב. אפשר לשחק לבד גם ללא חיבור.');
}).observe($('roomStatus'), { childList:true });
