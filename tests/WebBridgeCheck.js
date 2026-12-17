'use strict';
const assert = require('assert');
const vm = require('vm');
const fs = require('fs');
const events = [];
let open = false;
const values = () => ({textContent: ''});
const context = {
  window: {},
  document: {body: {classList: {toggle() {}}}},
  overlay: {hasAttribute: () => open, style: {setProperty() {}}},
  receive(event, data) { events.push([event, data]); if (event === 'voice.overlay') open = data.overlay === 'full'; },
  peakReadouts: {listening: values(), responding: values()},
  durationReadouts: {listening: values(), responding: values()},
  processTime: values(),
  formatVoiceTime: ms => (ms / 1000).toFixed(1) + ' s',
  formatProcessTime: ms => (ms / 1000).toFixed(2) + ' s'
};
vm.createContext(context);
vm.runInContext(fs.readFileSync('prototype/bridge.js', 'utf8'), context);
const frame = {open:true, docked:false, textScale:1, reactive:true, phase:'listening',
 command:'Hello', answer:'', tool:'', streaming:false, level:0.4, rx:85, tx:-1,
 rxMillis:1500, txMillis:0, processMillis:-1};
context.window.lunaPrototypeApply(frame);
assert.equal(context.peakReadouts.listening.textContent, '85%');
assert.equal(context.peakReadouts.responding.textContent, '—');
assert.equal(context.durationReadouts.listening.textContent, '1.5 s');
assert.equal(context.processTime.textContent, '—');
assert(events.some(([name, data]) => name === 'voice.text' && data.command === 'Hello'));
assert(events.some(([name, data]) => name === 'voice.level' && data.level === 0.4));
const steadyCount = events.length;
context.window.lunaPrototypeApply({...frame});
assert.equal(events.length, steadyCount, 'unchanged frames do not repeat voice events');
context.window.lunaPrototypeApply({...frame, rxMillis:1600});
assert.equal(events.length, steadyCount, 'timer updates do not reflow unchanged conversation text');
assert.equal(context.durationReadouts.listening.textContent, '1.6 s');
context.window.lunaPrototypeApply({...frame, phase:'responding', tx:40, level:.4});
assert.equal(events.filter(([name]) => name === 'voice.level').length, 2,
  'same audio level is reapplied when the active phase changes');
const before = events.length;
context.window.lunaPrototypeApply({...frame, open:false});
assert.equal(events[before][1].overlay, 'hidden');
assert.equal(events.length, before + 1);
context.window.lunaPrototypeApply({...frame, reactive:false, level:-1});
assert.equal(events.filter(([name]) => name === 'voice.level').length, 2);
console.log('LUNA WebView bridge passed');
