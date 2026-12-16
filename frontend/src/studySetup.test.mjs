import { test } from 'vitest';
import assert from 'node:assert/strict';
import { goalUnit, studyGoalPayload } from './studySetup.js';

test('maps each study goal type to the API unit', () => {
  assert.equal(goalUnit('TIME'), 'MINUTES');
  assert.equal(goalUnit('CONTENT'), 'ITEMS');
  assert.equal(goalUnit('ACTIVITY'), 'ACTIVITIES');
  assert.equal(goalUnit('PERFORMANCE'), 'PERCENT');
});

test('builds a weekly goal payload with normalized optional references', () => {
  assert.deepEqual(studyGoalPayload({
    title:'  Estudar Java  ', description:'  Spring e JVM  ', type:'TIME', periodType:'WEEKLY',
    startDate:'2026-12-14', endDate:'2026-12-20', targetValue:600,
  }), {
    parentGoalId:null,contestId:null,disciplineId:null,contentId:null,title:'Estudar Java',
    description:'Spring e JVM',type:'TIME',periodType:'WEEKLY',startDate:'2026-12-14',
    endDate:'2026-12-20',targetValue:600,unit:'MINUTES',
  });
});

test('allows daily and custom periods with correct date constraints', () => {
  assert.equal(studyGoalPayload({title:'Questões',type:'ACTIVITY',periodType:'DAILY',startDate:'2026-12-14',endDate:'2026-12-14',targetValue:20}).unit,'ACTIVITIES');
  assert.equal(studyGoalPayload({title:'Domínio',type:'PERFORMANCE',periodType:'CUSTOM',startDate:'2026-12-01',endDate:'2026-12-31',targetValue:85}).unit,'PERCENT');
});

test('rejects invalid goal dates, weekly duration and target', () => {
  assert.throws(()=>studyGoalPayload({title:'A',type:'TIME',periodType:'DAILY',startDate:'2026-12-14',endDate:'2026-12-15',targetValue:60}),RangeError);
  assert.throws(()=>studyGoalPayload({title:'A',type:'TIME',periodType:'WEEKLY',startDate:'2026-12-14',endDate:'2026-12-19',targetValue:60}),RangeError);
  assert.throws(()=>studyGoalPayload({title:'A',type:'PERFORMANCE',periodType:'CUSTOM',startDate:'2026-12-01',endDate:'2026-12-31',targetValue:101}),RangeError);
});
