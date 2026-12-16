import { test } from 'vitest';
import assert from 'node:assert/strict';
import { flashcardAttemptPayload } from './flashcardSetup.js';

test('normalizes a flashcard attempt payload', () => {
  assert.deepEqual(flashcardAttemptPayload({responseText:'  Liskov  ',rating:'GOOD',confidence:4,durationSeconds:28}), {
    responseText:'Liskov',rating:'GOOD',confidence:4,durationSeconds:28,
  });
  assert.equal(flashcardAttemptPayload({rating:'EASY',confidence:5,durationSeconds:0}).responseText,null);
});

test('rejects invalid flashcard ratings, confidence and duration', () => {
  assert.throws(()=>flashcardAttemptPayload({rating:'BAD',confidence:4,durationSeconds:10}),RangeError);
  assert.throws(()=>flashcardAttemptPayload({rating:'GOOD',confidence:0,durationSeconds:10}),RangeError);
  assert.throws(()=>flashcardAttemptPayload({rating:'GOOD',confidence:4,durationSeconds:-1}),RangeError);
});
