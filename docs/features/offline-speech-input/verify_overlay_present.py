"""在真实 OpenGL 中检查首页透明水面；不代表 Android 合成器或面板验收。"""
from pathlib import Path
import json
import moderngl
import numpy as np

root = Path(__file__).resolve().parents[3]
def shader(name):
    return (root / "shared/fablesol/glsl" / name).read_text(encoding="utf-8").replace("#version 300 es", "#version 330").replace("precision highp float;", "")
ctx = moderngl.create_standalone_context(require=330)
program = ctx.program(vertex_shader=shader("fullscreen.vert"), fragment_shader=shader("present.frag"))
vao = ctx.vertex_array(program, [])
scene = np.zeros((16, 16, 4), dtype=np.float32)
scene[4:12, 4:12] = (.12, .24, .36, .6)
texture = ctx.texture((16, 16), 4, scene.tobytes(), dtype="f4")
texture.filter = (moderngl.NEAREST, moderngl.NEAREST)
texture.use(0)
target = ctx.texture((16, 16), 4, dtype="f4")
frame = ctx.framebuffer([target])
frame.use()
ctx.viewport = (0, 0, 16, 16)
for name, value in dict(uScene=0, uBackdropColor=(1., 0., 0.), uViewportPx=(16., 16.), uCornerRadiusPx=0., uCornerRadiusBottomDeltaPx=0., uHdrHeadroom=3.6, uTransparentBackground=True, uHasForeground=False).items():
    program[name] = value
cases = 0
for linear in (False, True):
    for pq in (False, True):
        for opacity in (0., .5, 1.):
            program['uSceneLinear'] = linear
            program['uOutputPq'] = pq
            program['uPresentationAlpha'] = opacity
            vao.render(moderngl.TRIANGLES, vertices=3)
            actual = np.frombuffer(frame.read(components=4, dtype='f4'), np.float32).reshape(16,16,4)
            assert np.isfinite(actual).all()
            np.testing.assert_allclose(actual[...,3], scene[...,3] * opacity, atol=1e-6)
            np.testing.assert_array_equal(actual[scene[...,3] == 0], 0)
            if opacity == 0: np.testing.assert_array_equal(actual, 0)
            if not pq: np.testing.assert_allclose(actual[..., :3], scene[..., :3] * opacity, atol=1e-6)
            cases += 1
print(json.dumps(dict(passed=True, cases=cases, transparentPixelsRgbZero=True, renderer=ctx.info['GL_RENDERER'])))
