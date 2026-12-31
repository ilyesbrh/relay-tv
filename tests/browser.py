"""Exercise the actual HTTP server with a simulated TV. Run from the project root."""
import os
import subprocess
import urllib.request as req
from pathlib import Path
from tempfile import TemporaryDirectory
from playwright.sync_api import sync_playwright
work = TemporaryDirectory()
subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-encoding", "UTF-8", "-d", work.name,
                "tests/Test.java", "app/src/main/java/tv/lan/relay/Server.java"], check=True)
s=subprocess.Popen(['java','-cp',work.name,'tv.lan.relay.Test'],stdout=subprocess.PIPE,stdin=subprocess.PIPE,text=True,encoding='utf-8')
try:
    url=s.stdout.readline().strip()
    base,pin=url.split('#')
    def post(code,body,origin=base[:-1]):
        return req.urlopen(req.Request(base+'api',data=body.encode(),headers={'Origin':origin,'X-Relay':code})).read().decode()
    assert post('invalid','home')=='Denied'
    assert post('new','pair:'+pin,'https://example.com')=='Denied'
    assert post('new','pair:00000000').startswith('Check')
    assert req.urlopen(base+'RelayTV-Setup.ps1').read()==open('app/src/main/assets/RelayTV-Setup.ps1','rb').read()
    assert post('invalid','apps')=='Denied'
    assert post('invalid','launch:app0')=='Denied'
    with sync_playwright() as p:
        b=p.chromium.launch(executable_path=os.getenv('CHROMIUM_PATH'))
        for width in [360,1280]:
            pg=b.new_context(viewport=dict(width=width,height=800)).new_page()
            pg.set_default_timeout(4000)
            pg.on('pageerror',lambda e: print(e))
            pg.add_init_script('window.buzz=[]; navigator.vibrate=ms=>window.buzz.push(ms)')
            pg.goto(url if width==360 else base)
            if width!=360:
                pg.fill('#pin',pin)
                pg.click('#pair button')
            pg.wait_for_selector('#controls')
            assert pg.evaluate('document.documentElement.scrollWidth<=innerWidth')
            if width==360:
                extra=pg.context.new_page()
                extra.goto(base)
                extra.wait_for_selector('#controls',timeout=3000)
                assert extra.evaluate("getComputedStyle(document.body).userSelect")=='none'
                extra.close()
                pg.bring_to_front()
                up=pg.locator('#ring [data-c=up]')
                up.hover()
                pg.mouse.down()
                pg.wait_for_timeout(1150)
                pg.mouse.up()
                pg.wait_for_timeout(180)
            pg.wait_for_selector('#volume:enabled')
            assert pg.inner_text('#volText')=='40%'
            pg.locator('#volume').press('ArrowRight')
            pg.wait_for_timeout(140)
            assert pg.inner_text('#volText')=='47%'
            pg.click('#ok')
            assert pg.evaluate("document.querySelector('#ok').classList.contains('pulse') && window.buzz.at(-1)===12")
            if width==360:
                pg.locator('#homeDim').press('ArrowRight')
                pg.wait_for_timeout(140)
                assert pg.input_value('#level')=='1'
                assert pg.evaluate("document.getElementById('ok').getBoundingClientRect().width<90 && document.documentElement.scrollHeight<=innerHeight")
            pg.click('#appList')
            pg.wait_for_selector('.openApp')
            assert pg.locator('#catalog test').count()==0
            pg.fill('#filter','music')
            pg.click('[aria-label="Pin Music"]')
            pg.wait_for_selector('[aria-label="Unpin Music"]')
            pg.fill('#filter','cinema')
            pg.click('[aria-label="Pin Cinema"]')
            pg.wait_for_selector('[aria-label="Unpin Cinema"]')
            pg.fill('#filter','')
            pg.click('[aria-label="Move Cinema to front"]')
            pg.wait_for_selector('[aria-label="Move Music to front"]')
            pg.click('[aria-label="Unpin Music"]')
            pg.wait_for_selector('[aria-label="Pin Music"]')
            pg.click('#dismiss')
            pg.click('.quickLaunch')
            pg.wait_for_timeout(200)
            pg.keyboard.press('Alt+1')
            pg.wait_for_timeout(200)
            pg.click('#previous')
            pg.wait_for_timeout(150)
            pg.click('#appList')
            pg.fill('#filter','Cinema')
            pg.click('[aria-label="Unpin Cinema"]')
            pg.wait_for_selector('[aria-label="Pin Cinema"]')
            pg.click('#dismiss')
            pg.click('.orbits [data-c=home]')
            pg.keyboard.press('ArrowDown')
            pg.click('#keyboard')
            pg.fill('#message','héllo TV')
            pg.click('#send .primary')
            pg.click('#close')
            pg.click('#mouse')
            pg.click('#pad')
            pg.wait_for_timeout(300)
            assert pg.input_value('#message')==''
            pg.click('#tap')
            if width<801:pg.click('#tools')
            pg.wait_for_selector('#paired button')
            assert pg.locator('#paired button').count()==2
            assert pg.locator('#paired test').count()==0
            assert pg.evaluate('document.documentElement.scrollWidth<=innerWidth')
            pg.click('#half')
            pg.wait_for_timeout(120)
            pg.click('#amber')
            pg.click('#reset')
            pg.wait_for_timeout(140)
            pg.locator('#paired button').first.click()
            pg.locator('#paired button').last.click()
            pg.click('[data-c=btSettings]')
            pg.wait_for_timeout(160)
            pg.click('#remote')
            assert pg.is_visible('#ring')
            if width==1280:
                s.stdin.write('x')
                s.stdin.flush();s.wait(3)
                pg.click('.orbits [data-c=back]');pg.wait_for_selector('#login')
            pg.close()
        b.close()
    output=s.stdout.read().splitlines();print(output)
    assert output.count("up")>=7
    output=output[output.count("up"):]
    assert output[:3]==['volume:7','ok','dim:1']
    assert output.count('volume:7')==output.count('ok')==2
    output=[x for x in output if x not in ('volume:7','ok','dim:1')]
    assert output==['pin:app1','pin:app0','first:app0','unpin:app1','launch:app0','launch:app0','previous','unpin:app0','home','down','type:héllo TV','tap','tap','dim:50','warm:on','dim:0','disconnect:one','connect:two','btSettings']*2
finally:
    s.kill()
    s.wait()
    work.cleanup()
