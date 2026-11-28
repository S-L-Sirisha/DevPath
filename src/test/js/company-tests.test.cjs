const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const appPath = path.join(__dirname, '../../main/resources/static/app.js');
const appSource = fs.readFileSync(appPath, 'utf8');

function bootApp() {
  const listeners = {};
  const html = { value: '', set innerHTML(value) { this.value = value; }, get innerHTML() { return this.value; } };
  const storage = new Map();
  const appRoot = {
    addEventListener: (name, fn) => { listeners[name] = fn; },
    get innerHTML() { return html.innerHTML; },
    set innerHTML(value) { html.innerHTML = value; }
  };
  const document = {
    body: { classList: { toggle() {} } },
    querySelector(selector) {
      if (selector === '#app') return appRoot;
      if (selector === '#timer') return null;
      return null;
    },
    querySelectorAll() { return []; },
    getElementById(id) { return id === 'companyTestSetup' ? { scrollIntoView() {} } : null; }
  };
  const localStorage = {
    getItem: key => storage.has(key) ? storage.get(key) : null,
    setItem: (key, value) => storage.set(key, value)
  };
  const sessionStorage = { getItem: () => null, setItem() {}, removeItem() {} };
  const context = vm.createContext({
    document, localStorage, sessionStorage, window: { scrollTo() {} },
    setInterval: () => 1, clearInterval() {}, confirm: () => true,
    console, Date, Math, Array, Object, String, Number, JSON, Error, Map
  });
  vm.runInContext(appSource, context, { filename: 'app.js' });
  return { context, appRoot, listeners };
}

function click(listeners, action, extra = {}) {
  listeners.click({
    target: { closest: () => ({ dataset: { action, ...extra } }) },
    preventDefault() {}
  });
}

test('every company card shares the working test flow; TCS renders, accepts answers, and scores', () => {
  const { context, appRoot, listeners } = bootApp();
  const companies = ['TCS', 'Infosys', 'Wipro', 'Accenture', 'Cognizant', 'Capgemini', 'Amazon', 'Microsoft', 'Google'];
  assert.match(appSource, /data-action="chooseCompany"/);
  assert.match(appSource, /data-action="startTest"/);
  assert.match(appSource, /document\.getElementById\('companyTestSetup'\)\?\.scrollIntoView/);

  vm.runInContext("state.user={id:999,fullName:'Test Student',email:'test-student@example.test'};state.view='Company Tests';", context);
  context.render();
  for (const company of companies) assert.ok(appRoot.innerHTML.includes(`data-company="${company}"`), `${company} card is rendered`);
  for (const company of companies) {
    click(listeners, 'chooseCompany', { company });
    assert.match(appRoot.innerHTML, new RegExp(`${company} practice setup`), `${company} opens the shared setup`);
  }
  click(listeners, 'chooseCompany', { company: 'TCS' });
  assert.match(appRoot.innerHTML, /TCS practice setup/);
  assert.match(appRoot.innerHTML, /Start practice test/);

  click(listeners, 'startTest');
  assert.match(appRoot.innerHTML, /TCS · Question 1 of 10 · Quantitative/);
  assert.match(appRoot.innerHTML, /percentage increase/);
  assert.equal((appRoot.innerHTML.match(/class="answer-option /g) || []).length, 4);

  click(listeners, 'answer', { index: '1' });
  assert.equal(vm.runInContext('state.test.answers[0]', context), 1);
  click(listeners, 'submitTest');
  const result = JSON.parse(vm.runInContext('JSON.stringify(state.test.result)', context));
  assert.equal(result.correct, 1);
  assert.equal(result.incorrect, 0);
  assert.equal(result.unanswered, 9);
  assert.equal(result.percentage, 10);
  assert.match(appRoot.innerHTML, /TCS test finished/);
  assert.match(appRoot.innerHTML, /10%/);
});

test('the shared test bank has valid question options and answer indexes', () => {
  const match = appSource.match(/const testQuestions\s*=\s*(\[[\s\S]*?\]);\s*\r?\nconst state\s*=/);
  assert.ok(match, 'test question bank is present');
  const questions = vm.runInNewContext(match[1]);
  assert.equal(questions.length, 10);
  for (const question of questions) {
    assert.ok(question.q.trim());
    assert.equal(question.o.length, 4);
    assert.ok(question.o.every(option => option.trim()));
    assert.ok(Number.isInteger(question.a) && question.a >= 0 && question.a < question.o.length);
  }
});

test('every DSA company and topic filter returns at least one catalog problem', () => {
  const { context, appRoot } = bootApp();
  vm.runInContext("state.user={id:999,fullName:'Test Student',email:'filter-test@example.test'};state.view='DSA Practice';", context);
  const companies = ['TCS', 'Infosys', 'Wipro', 'Accenture', 'Cognizant', 'Capgemini', 'Amazon', 'Microsoft', 'Google'];
  const topics = ['Arrays', 'Strings', 'Linked Lists', 'Stacks', 'Queues', 'Searching', 'Sorting', 'Recursion', 'Trees', 'Binary Search Trees', 'Graphs', 'Dynamic Programming', 'Greedy Algorithms', 'Hashing'];
  for (const company of companies) {
    vm.runInContext(`state.dsa.company=${JSON.stringify(company)};state.dsa.topic='';`, context);
    context.render();
    assert.doesNotMatch(appRoot.innerHTML, /No problems match those filters/, `${company} has practice problems`);
  }
  for (const topic of topics) {
    vm.runInContext(`state.dsa.company='';state.dsa.topic=${JSON.stringify(topic)};`, context);
    context.render();
    assert.doesNotMatch(appRoot.innerHTML, /No problems match those filters/, `${topic} has practice problems`);
  }
});

test('DSA filters show related problems when selected filters have no exact overlap', () => {
  const { context, appRoot } = bootApp();
  vm.runInContext("state.user={id:999,fullName:'Test Student',email:'combined-filter@example.test'};state.view='DSA Practice';state.dsa.topic='Searching';state.dsa.company='Accenture';", context);
  context.render();
  assert.doesNotMatch(appRoot.innerHTML, /No problems match those filters/);
  assert.match(appRoot.innerHTML, /Binary Search|Coin Change|Number of Islands|Trapping Rain Water/);
});
