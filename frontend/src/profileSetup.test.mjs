import { test } from 'vitest';
import assert from 'node:assert/strict';
import { availabilityExceptionPayload, availabilitySettingsPayload, availabilityWindowPayload } from './profileSetup.js';

test('validates availability capacity and buffer', () => {
  assert.deepEqual(availabilitySettingsPayload({availabilityType:'HYBRID',weeklyMaxMinutes:1200,dailyTargetMinutes:120,dailyMaxMinutes:240,bufferPercent:15}), {
    availabilityType:'HYBRID',weeklyMaxMinutes:1200,dailyTargetMinutes:120,dailyMaxMinutes:240,bufferPercent:15,
  });
  assert.throws(()=>availabilitySettingsPayload({availabilityType:'FIXED',weeklyMaxMinutes:100,dailyTargetMinutes:180,dailyMaxMinutes:120,bufferPercent:15}),RangeError);
  assert.throws(()=>availabilitySettingsPayload({availabilityType:'FIXED',weeklyMaxMinutes:100,dailyTargetMinutes:60,dailyMaxMinutes:120,bufferPercent:5}),RangeError);
});

test('validates weekly windows and preference', () => {
  assert.equal(availabilityWindowPayload({dayOfWeek:1,startTime:'19:00',endTime:'21:00',preference:'PREFERRED'}).dayOfWeek,1);
  assert.throws(()=>availabilityWindowPayload({dayOfWeek:8,startTime:'19:00',endTime:'21:00',preference:'PREFERRED'}),RangeError);
  assert.throws(()=>availabilityWindowPayload({dayOfWeek:1,startTime:'21:00',endTime:'19:00',preference:'PREFERRED'}),RangeError);
});

test('validates full-day and timed availability exceptions', () => {
  assert.equal(availabilityExceptionPayload({date:'2026-12-16',type:'UNAVAILABLE'}).startTime,null);
  assert.equal(availabilityExceptionPayload({date:'2026-12-16',type:'ADDITIONAL',startTime:'18:00',endTime:'20:00'}).endTime,'20:00');
  assert.throws(()=>availabilityExceptionPayload({date:'2026-12-16',type:'ADDITIONAL'}),RangeError);
  assert.throws(()=>availabilityExceptionPayload({date:'2026-12-16',type:'UNAVAILABLE',startTime:'18:00'}),RangeError);
});
