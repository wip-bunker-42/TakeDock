import assert from 'node:assert/strict';
import test from 'node:test';
import { load } from 'cheerio';

test('WebdriverIO can query HTML with the updated selector dependencies', () => {
  const $ = load(
    '<section><p data-phone="ok">Battery</p><p>Idle</p></section>',
  );
  assert.equal($('section > p[data-phone="ok"]').text(), 'Battery');
  assert.equal($('section > p:last').text(), 'Idle');
  assert.equal($('p').filter(':first').length, 1);
});
