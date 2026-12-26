import assert from 'node:assert/strict';
import { test } from 'node:test';
import { serializeCsv } from './csvExport.js';

test('serializeCsv quotes cells and escapes quotes, commas, and line breaks', () => {
    const csv = serializeCsv(['Name', 'Notes'], [['Taylor, Demo', 'Said "hello"\nagain']]);

    assert.equal(csv, '\uFEFF"Name","Notes"\r\n"Taylor, Demo","Said ""hello""\nagain"\r\n');
});

test('serializeCsv protects formula-prefixed cells and emits empty values safely', () => {
    const csv = serializeCsv(['Email', 'Phone'], [[' =1+1', null]]);

    assert.equal(csv, '\uFEFF"Email","Phone"\r\n"\' =1+1",""\r\n');
});