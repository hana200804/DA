import assert from 'node:assert/strict';
import test from 'node:test';
import configure from '../vite.config.ts';

test('Vite chấp nhận api và demo, báo lỗi khi chế độ dữ liệu sai', () => {
  const run = () => configure({ command: 'build', mode: 'production' });
  const original = process.env.VITE_DATA_MODE;
  try {
    for (const mode of ['api', 'demo']) {
      process.env.VITE_DATA_MODE = mode;
      assert.doesNotThrow(run);
    }
    process.env.VITE_DATA_MODE = 'invalid';
    assert.throws(run, /VITE_DATA_MODE/);
  } finally {
    if (original === undefined) delete process.env.VITE_DATA_MODE;
    else process.env.VITE_DATA_MODE = original;
  }
});
