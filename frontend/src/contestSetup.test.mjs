import { test } from 'vitest';
import assert from 'node:assert/strict';
import { noticeMappingPayload } from './contestSetup.js';

test('creates explicit confirmed manual mappings with optional depth', () => {
  assert.deepEqual(noticeMappingPayload({contentId:'content-1',requiredDepthId:'depth-2',importanceWeight:2.5,notes:'  Cobertura direta  '}), {
    contentId:'content-1',requiredDepthId:'depth-2',importanceWeight:2.5,status:'CONFIRMED',
    origin:'MANUAL',confidence:1,notes:'Cobertura direta',
  });
  assert.equal(noticeMappingPayload({contentId:'content-1'}).requiredDepthId,null);
});

test('rejects mappings without content or with negative weight', () => {
  assert.throws(()=>noticeMappingPayload({contentId:''}),RangeError);
  assert.throws(()=>noticeMappingPayload({contentId:'content-1',importanceWeight:-1}),RangeError);
});
