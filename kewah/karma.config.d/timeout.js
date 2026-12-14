// Mocha's 2-second limit per test is too short for the fuzz tests in the browser on a slow or busy machine: each
// combines hundreds of bitmaps, and Kotlin/JS emulates the 64-bit words they are made of. 30 seconds is a limit, not a
// wait.
config.client = config.client || {};
config.client.mocha = Object.assign(config.client.mocha || {}, { timeout: 30000 });
