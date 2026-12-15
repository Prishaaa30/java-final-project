import { spawn, spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

function collectJavaFiles(dir, acc = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const fullPath = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      collectJavaFiles(fullPath, acc);
    } else if (entry.name.endsWith('.java')) {
      acc.push(fullPath);
    }
  }
  return acc;
}

function buildJavaBackend() {
  const srcDir = path.resolve('backend', 'src');
  const outDir = path.resolve('backend', 'out');
  fs.mkdirSync(outDir, { recursive: true });
  const javaFiles = collectJavaFiles(srcDir);
  if (javaFiles.length === 0) {
    console.error('No Java source files found in backend/src.');
    process.exit(1);
  }
  const result = spawnSync('javac', ['--release', '21', '-encoding', 'UTF-8', '-d', outDir, ...javaFiles], {
    stdio: 'inherit'
  });
  if (result.status !== 0) {
    process.exit(result.status ?? 1);
  }
}

function spawnJavaClass(mainClass) {
  buildJavaBackend();
  const classpath = `out${path.delimiter}lib${path.sep}*`;
  return spawn('java', ['-cp', classpath, mainClass], {
    cwd: path.resolve('backend'),
    stdio: 'inherit'
  });
}

function spawnNpm(args) {
  if (process.platform === 'win32') {
    return spawn('cmd.exe', ['/d', '/s', '/c', `npm ${args.join(' ')}`], { stdio: 'inherit' });
  }
  return spawn('npm', args, { stdio: 'inherit' });
}

const backendOnly = process.argv.includes('--backend-only');
const guiMode = process.argv.includes('--gui');
const children = guiMode
  ? [spawnJavaClass('com.timetable.gui.TimetableSwingApp')]
  : backendOnly
    ? [spawnJavaClass('com.timetable.TimetableApplication')]
    : [spawnJavaClass('com.timetable.TimetableApplication'), spawnNpm(['--prefix', 'frontend', 'run', 'dev'])];

function shutdown() {
  for (const child of children) {
    if (!child.killed) {
      child.kill();
    }
  }
}

process.on('SIGINT', () => {
  shutdown();
  process.exit(0);
});

process.on('SIGTERM', () => {
  shutdown();
  process.exit(0);
});

for (const child of children) {
  child.on('exit', (code) => {
    if (code && code !== 0) {
      shutdown();
      process.exit(code);
    }
  });
}
