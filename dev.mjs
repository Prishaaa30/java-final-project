import { spawn } from 'node:child_process';

function spawnNpm(args) {
  if (process.platform === 'win32') {
    return spawn('cmd.exe', ['/d', '/s', '/c', `npm ${args.join(' ')}`], { stdio: 'inherit' });
  }
  return spawn('npm', args, { stdio: 'inherit' });
}

const children = [
  spawnNpm(['--prefix', 'backend', 'run', 'dev']),
  spawnNpm(['--prefix', 'frontend', 'run', 'dev'])
];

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
