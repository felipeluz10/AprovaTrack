import test from 'node:test';
import assert from 'node:assert/strict';
import { accuracyPercentage, elapsedSeconds, filterActivities, formatDuration, questionResultPayload } from './studyExecution.mjs';

test('formats durations without losing hours or negative safety', () => {
  assert.equal(formatDuration(0), '00:00:00');
  assert.equal(formatDuration(3661), '01:01:01');
  assert.equal(formatDuration(-4), '00:00:00');
});

test('counts only elapsed time while a session is running', () => {
  const running = { status: 'RUNNING', activeSeconds: 120 };
  const paused = { status: 'PAUSED', activeSeconds: 120 };
  assert.equal(elapsedSeconds(running, 10_000, 13_500), 123);
  assert.equal(elapsedSeconds(paused, 10_000, 13_500), 120);
});

test('filters active, completed and exact statuses', () => {
  const activities = [{status:'PLANNED'}, {status:'PARTIAL'}, {status:'COMPLETED'}, {status:'CANCELED'}];
  assert.deepEqual(filterActivities(activities, 'ACTIVE').map(a=>a.status), ['PLANNED','PARTIAL']);
  assert.deepEqual(filterActivities(activities, 'COMPLETED').map(a=>a.status), ['COMPLETED']);
});

test('calculates incorrect answers and normalizes optional source', () => {
  assert.deepEqual(questionResultPayload(10, 7, '  Simulado  '), {
    questionCount:10, correctCount:7, incorrectCount:3, source:'Simulado',
  });
  assert.equal(questionResultPayload(5, 5).incorrectCount, 0);
  assert.equal(questionResultPayload(5, 2, '  ').source, null);
});

test('rejects impossible question counts', () => {
  assert.throws(() => questionResultPayload(0, 0), RangeError);
  assert.throws(() => questionResultPayload(5, 6), RangeError);
  assert.throws(() => questionResultPayload(5.5, 2), RangeError);
});

test('keeps API accuracy as a percentage instead of multiplying twice', () => {
  assert.equal(accuracyPercentage(82.5), 82.5);
  assert.equal(accuracyPercentage(null), null);
});
