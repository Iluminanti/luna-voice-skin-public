// The only inputs are snapshots from the Kiosk Satellite voice skin lifecycle.
window.lunaPrototypeApply = function (data) {
  const isOpen = overlay.hasAttribute('data-open');
  if (!data.open) {
    if (isOpen) receive('voice.overlay', {overlay: 'hidden'});
    return;
  }
  if (!isOpen) receive('voice.overlay', {overlay: 'full'});
  document.body.classList.toggle('prototype-docked', data.docked);
  overlay.style.setProperty('--prototype-text-scale', String(data.textScale));
  receive('voice.appearance', {reactive: data.reactive});
  receive('voice.state', {state: data.phase});
  receive('voice.text', {command: data.command, answer: data.answer,
    tools: data.tool ? [data.tool] : [], streaming: data.streaming});
  if (data.reactive && data.level >= 0) receive('voice.level', {level: data.level});
  // Use the host-side cumulative measurements so samples between draws are not lost.
  peakReadouts.listening.textContent = data.rx < 0 ? '—' : data.rx + '%';
  peakReadouts.responding.textContent = data.tx < 0 ? '—' : data.tx + '%';
  durationReadouts.listening.textContent = data.rxMillis > 0 || data.phase === 'listening'
    ? formatVoiceTime(data.rxMillis) : '—';
  durationReadouts.responding.textContent = data.txMillis > 0 || data.phase === 'responding'
    ? formatVoiceTime(data.txMillis) : '—';
  processTime.textContent = data.processMillis < 0 ? '—' : formatProcessTime(data.processMillis);
};
