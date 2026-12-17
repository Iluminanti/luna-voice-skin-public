// Apply only changes: unchanged conversation text must not trigger layout every tick.
let lastPrototypeFrame = null;
function setPrototypeReadout(node, value) {
  if (node.textContent !== value) node.textContent = value;
}
window.lunaPrototypeApply = function (data) {
  const isOpen = overlay.hasAttribute('data-open');
  if (!data.open) {
    if (isOpen) receive('voice.overlay', {overlay: 'hidden'});
    lastPrototypeFrame = null;
    return;
  }
  if (!isOpen) {
    receive('voice.overlay', {overlay: 'full'});
    lastPrototypeFrame = null;
  }
  const previous = lastPrototypeFrame;
  if (!previous || previous.docked !== data.docked)
    document.body.classList.toggle('prototype-docked', data.docked);
  if (!previous || previous.textScale !== data.textScale)
    overlay.style.setProperty('--prototype-text-scale', String(data.textScale));
  if (!previous || previous.reactive !== data.reactive)
    receive('voice.appearance', {reactive: data.reactive});
  const phaseChanged = !previous || previous.phase !== data.phase;
  if (phaseChanged) receive('voice.state', {state: data.phase});
  if (!previous || previous.command !== data.command || previous.answer !== data.answer ||
      previous.tool !== data.tool || previous.streaming !== data.streaming) {
    receive('voice.text', {command: data.command, answer: data.answer,
      tools: data.tool ? [data.tool] : [], streaming: data.streaming});
  }
  if (data.reactive && data.level >= 0 &&
      (phaseChanged || !previous || !previous.reactive || previous.level !== data.level))
    receive('voice.level', {level: data.level});
  // Use host-side cumulative measurements so samples between draws are not lost.
  setPrototypeReadout(peakReadouts.listening, data.rx < 0 ? '—' : data.rx + '%');
  setPrototypeReadout(peakReadouts.responding, data.tx < 0 ? '—' : data.tx + '%');
  setPrototypeReadout(durationReadouts.listening, data.rxMillis > 0 || data.phase === 'listening'
    ? formatVoiceTime(data.rxMillis) : '—');
  setPrototypeReadout(durationReadouts.responding, data.txMillis > 0 || data.phase === 'responding'
    ? formatVoiceTime(data.txMillis) : '—');
  setPrototypeReadout(processTime, data.processMillis < 0 ? '—' : formatProcessTime(data.processMillis));
  lastPrototypeFrame = data;
};
