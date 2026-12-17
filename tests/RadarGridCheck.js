'use strict';
const assert = require('assert');
const fs = require('fs');
const vm = require('vm');
const html = fs.readFileSync('preview/index.html', 'utf8');
const match = html.match(/  function fitRadarChart\(\) \{[\s\S]*?\n  \}/);
assert(match, 'radar sizing function must be present in the preview');
let chartWidth = 201, panelHeight = 250;
const chart = {getBoundingClientRect: () => ({width: chartWidth})};
const panel = {getBoundingClientRect: () => ({height: panelHeight}), style: {height: ''}};
const context = {linkChart: chart, linkPanel: panel, getComputedStyle: node => node === chart
  ? {borderLeftWidth:'0px', borderRightWidth:'1px'}
  : {borderTopWidth:'1px', borderBottomWidth:'1px'}};
vm.createContext(context);
vm.runInContext(match[0] + '\nfitRadarChart();', context);
assert.equal(panel.style.height, '202px', 'table height includes borders around square chart content');
chartWidth = 121; panelHeight = 202;
vm.runInContext('fitRadarChart();', context);
assert.equal(panel.style.height, '122px', 'resizing maintains a square chart');
chartWidth = 0;
vm.runInContext('fitRadarChart();', context);
assert.equal(panel.style.height, '122px', 'hidden or zero-width chart is ignored');
console.log('LUNA radar grid sizing passed');
