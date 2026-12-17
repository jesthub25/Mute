// Kullanım: node smoke.js <server.jar> <plugin.jar> <minecraft sürümü> <java>
// Sunucuyu açar, iki botla bağlanır ve pluginin tüm özelliklerini dener.
const { spawn } = require('child_process')
const fs = require('fs')
const path = require('path')
const mineflayer = require('mineflayer')

const [serverJar, pluginJar, version, java = 'java'] = process.argv.slice(2).map((a, i) => i < 2 ? path.resolve(a) : a)
const dir = path.resolve('server')
const PORT = 25599
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

let server
let log = ''

async function until (what, test, timeout = 20000) {
  const end = Date.now() + timeout
  while (Date.now() < end) {
    const value = test()
    if (value) return value
    await sleep(50)
  }
  throw new Error('Beklenen olmadı: ' + what)
}

async function startServer (attemptsLeft = 2) {
  log = ''
  server = spawn(java, ['-Xmx1500M', '-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-jar', serverJar, 'nogui'], { cwd: dir })
  const collect = data => { log += data; process.stdout.write(data) }
  server.stdout.on('data', collect)
  server.stderr.on('data', collect)
  try {
    await until('sunucunun açılması', () => /Done \(/.test(log), 150000)
  } catch (e) {
    // CI makinesinde sunucu bazen pluginler yüklenmeden takılıyor; plugin yüklendiyse hata gerçektir
    if (attemptsLeft === 0 || log.includes('MutePlugin')) throw e
    console.log('Sunucu pluginler yüklenmeden takıldı, yeniden deneniyor')
    const exited = new Promise(resolve => server.once('exit', resolve))
    server.kill('SIGKILL')
    await exited
    return startServer(attemptsLeft - 1)
  }
  if (!/MutePlugin v[\d.]+ etkinleştirildi/.test(log)) throw new Error('Plugin etkinleşmedi')
}

async function stopServer () {
  const exited = new Promise(resolve => server.once('exit', resolve))
  server.stdin.write('stop\n')
  await Promise.race([exited, sleep(60000).then(() => { throw new Error('Sunucu kapanmadı') })])
}

const consoleCmd = line => server.stdin.write(line + '\n')

async function join (username) {
  const bot = mineflayer.createBot({ host: '127.0.0.1', port: PORT, username, version, auth: 'offline' })
  bot.lines = []
  bot.on('messagestr', text => bot.lines.push(text))
  bot.on('error', e => console.log(username, 'hata', e))
  bot.on('kicked', reason => console.log(username, 'atıldı', JSON.stringify(reason)))
  let spawned = false
  bot.once('spawn', () => { spawned = true })
  await until(username + ' girişi', () => spawned, 60000)
  return bot
}

const saw = (bot, text, timeout) => until(`${bot.username} şunu görmeli: ${text}`, () => bot.lines.some(l => l.includes(text)), timeout)

async function notSeen (bot, text) {
  await sleep(1500)
  if (bot.lines.some(l => l.includes(text))) throw new Error(`${bot.username} şunu görmemeliydi: ${text}`)
}

async function step (name, action) {
  console.log('\n=== ' + name)
  await action()
  console.log('::notice title=' + version + '::' + name + ' ✔')
}

async function main () {
  fs.rmSync(dir, { recursive: true, force: true })
  fs.mkdirSync(path.join(dir, 'plugins'), { recursive: true })
  fs.copyFileSync(pluginJar, path.join(dir, 'plugins', 'MutePlugin.jar'))
  fs.writeFileSync(path.join(dir, 'eula.txt'), 'eula=true\n')
  fs.writeFileSync(path.join(dir, 'server.properties'), [
    'online-mode=false', 'server-port=' + PORT, 'level-type=flat', 'view-distance=3', 'simulation-distance=3',
    'spawn-monsters=false', 'spawn-animals=false', 'spawn-npcs=false', 'allow-nether=false',
    'enforce-secure-profile=false', 'gamemode=creative', 'max-players=5', ''].join('\n'))

  await startServer()
  const staff = await join('Yetkili')
  let player = await join('Oyuncu')
  consoleCmd('op Yetkili')
  await sleep(1500)

  // Beklenen boyut/başlık kontrolüyle GUI'yi açar
  const openHistory = async () => {
    let window = null
    staff.once('windowOpen', w => { window = w })
    staff.chat('/muteler gui oyuncu')
    await until('GUI açılması', () => window)
    await sleep(300)
    return staff.currentWindow
  }
  const title = () => JSON.stringify(staff.currentWindow && staff.currentWindow.title)
  const click = slot => { staff.clickWindow(slot, 0, 0).catch(() => {}) }

  await step('Masum mesaj ("sık sık") geçiyor', async () => {
    player.chat('sık sık geliyorum')
    await saw(staff, 'sık sık geliyorum')
  })

  await step('Yasaklı kelime otomatik mute atıyor, mesaj gizleniyor', async () => {
    player.chat('sen tam bir piç!')
    await saw(staff, 'Otomatik Mute Sistemi')
    await notSeen(staff, 'sen tam bir')
  })

  await step('Muteli oyuncu konuşamıyor', async () => {
    player.chat('beni duyan var mı')
    await saw(player, 'Susturuldunuz!')
    await notSeen(staff, 'beni duyan var mı')
  })

  await step('/mutesebep bilgileri gösteriyor', async () => {
    staff.chat('/mutesebep Oyuncu')
    await saw(staff, 'Otomatik Sistem')
    await saw(staff, 'Tetikleyen Mesaj')
  })

  await step('/muteler gui ilk mute devam ederken de açılıyor, item alınamıyor', async () => {
    const window = await openHistory()
    if (window.slots.length < 54 || !window.slots[0] || window.slots[0].name !== 'paper') throw new Error('GUI içeriği hatalı')
    if (!JSON.stringify(window.slots[0]).includes('Devam Ediyor')) throw new Error('Aktif mute GUI\'de yok')
    click(0)
    await sleep(1000)
    staff.closeWindow(staff.currentWindow)
    await sleep(500)
    if (staff.inventory.items().some(i => i.name === 'paper')) throw new Error('GUI\'den item alınabildi')
  })

  await step('/unmute konuşmayı açıyor', async () => {
    staff.chat('/unmute oyuncu')
    await saw(player, 'Muten sona erdi')
    await saw(staff, 'Mutesi Açıldı')
    player.chat('tekrar merhaba')
    await saw(staff, 'tekrar merhaba')
  })

  await step('Geçersiz süre ve yetkisiz kullanım reddediliyor', async () => {
    staff.chat('/mute Oyuncu 99999999999999999999d test')
    await saw(staff, 'Geçersiz süre')
    player.chat('/mute Yetkili 1h test')
    await sleep(1500)
    consoleCmd('mutesebep Yetkili')
    await until('yetkisiz mute atılmamalı', () => /Oyuncu bulunamadı|aktif bir mutesi yok/.test(log))
  })

  await step('Süresi dolan mute kendiliğinden kalkıyor', async () => {
    player.lines.length = 0
    consoleCmd('mute Oyuncu 3s kisa test')
    await saw(player, 'Susturuldunuz!')
    await saw(player, 'Muten sona erdi', 8000)
    player.chat('sure doldu')
    await saw(staff, 'sure doldu')
  })

  await step('GUI sayfaları ileri-geri-ileri geziliyor', async () => {
    for (let i = 0; i < 100; i++) consoleCmd('mute Oyuncu 1h sayfa ' + i)
    await until('100. mute', () => log.includes('sayfa 99'))
    await openHistory()
    for (const [slot, page] of [[53, 2], [53, 3], [45, 2], [45, 1], [53, 2]]) {
      click(slot)
      await until('sayfa ' + page + ', açık olan: ' + title(), () => title().includes(`(${page}/3)`), 6000)
      await sleep(400)
    }
    staff.closeWindow(staff.currentWindow)
  })

  await step('Mute ve geçmiş sunucu yeniden başlayınca korunuyor', async () => {
    staff.quit(); player.quit()
    await sleep(500)
    await stopServer()
    checkLog()
    await startServer()
    player = await join('Oyuncu')
    player.chat('hala muteli miyim')
    await saw(player, 'sayfa 99')
    player.quit()
    await sleep(1000)
    consoleCmd('unmute oyuncu')
    await until('çevrimdışı oyuncunun mutesi açılmalı', () => log.includes('Mutesi Açıldı'))
    await stopServer()
    checkLog()
  })
}

function checkLog () {
  const bad = log.split('\n').filter(l => /com\.muteplugin|Legacy plugin MutePlugin|\[MutePlugin\].*(hata|kapatılıyor)|(ERROR|WARN).*MutePlugin/i.test(l))
  if (bad.length) throw new Error('Sunucu logunda plugin hatası: ' + bad.slice(0, 5).join(' | '))
}

main().then(() => process.exit(0)).catch(e => {
  console.log('::error title=' + version + '::' + String(e.message).replace(/\r?\n/g, ' ') +
    '%0A--- log ---%0A' + log.split('\n').slice(-25).join('%0A'))
  if (server) server.kill('SIGKILL')
  process.exit(1)
})
