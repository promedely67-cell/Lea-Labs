package com.example.ui.components

import com.example.data.model.LightingPreset
import com.example.data.model.Scene3d
import org.json.JSONArray
import org.json.JSONObject

object Viewer3dHtmlBuilder {

    /**
     * Serializes the current scene + lighting + viewer flags into JSON that can be injected
     * at initial load OR pushed dynamically via `window.velaApplyState(...)` without resetting the camera.
     */
    fun buildScenePayloadJson(
        scene: Scene3d?,
        lighting: LightingPreset,
        lightIntensity: Float,
        ambientStrength: Float,
        wireframe: Boolean,
        autoRotate: Boolean,
        showGrid: Boolean,
        showShadow: Boolean,
        selectedPartId: String?
    ): String {
        val partsArr = JSONArray()
        scene?.parts?.forEach { p ->
            partsArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("shape", p.shape.id)
                    put("px", p.position.x.toDouble())
                    put("py", p.position.y.toDouble())
                    put("pz", p.position.z.toDouble())
                    put("rx", p.rotationDeg.x.toDouble())
                    put("ry", p.rotationDeg.y.toDouble())
                    put("rz", p.rotationDeg.z.toDouble())
                    put("sx", p.scale.x.toDouble())
                    put("sy", p.scale.y.toDouble())
                    put("sz", p.scale.z.toDouble())
                    put("color", p.colorHex)
                    put("mat", p.material.id)
                    put("rough", p.roughness.toDouble())
                    put("metal", p.metalness.toDouble())
                    put("emissive", p.emissiveIntensity.toDouble())
                    put("opacity", p.material.opacity.toDouble())
                    put("selected", p.id == selectedPartId)
                }
            )
        }

        val importedJson = scene?.importedMesh?.let { raw ->
            val vArr = JSONArray()
            raw.vertices.forEach { vArr.put(it.toDouble()) }
            val iArr = JSONArray()
            // Cap preview triangle count for smooth 60fps software rendering (exports still keep full mesh!)
            val limit = minOf(raw.indices.size, 9600)
            for (i in 0 until limit) iArr.put(raw.indices[i])
            JSONObject().apply {
                put("v", vArr)
                put("i", iArr)
                put("color", raw.colorHex)
                put("mat", raw.material.id)
                put("rough", raw.roughness.toDouble())
                put("metal", raw.metalness.toDouble())
                put("emissive", raw.emissiveIntensity.toDouble())
                put("opacity", raw.material.opacity.toDouble())
            }
        }

        val lightingJson = JSONObject().apply {
            put("bgTop", lighting.bgTopHex)
            put("bgBottom", lighting.bgBottomHex)
            put("grid", lighting.gridHex)
            put("key", lighting.keyColorHex)
            put("fill", lighting.fillColorHex)
            put("rim", lighting.rimColorHex)
            put("intensity", lightIntensity.toDouble())
            put("ambient", ambientStrength.toDouble())
            put("darkBg", lighting.isDarkBg)
        }

        return JSONObject().apply {
            put("parts", partsArr)
            put("imported", importedJson ?: JSONObject.NULL)
            put("lighting", lightingJson)
            put("wireframe", wireframe)
            put("autoRotate", autoRotate)
            put("showGrid", showGrid)
            put("showShadow", showShadow)
        }.toString()
    }

    /**
     * Generates a 100% self-contained, offline-capable HTML5 Canvas 3D engine (ZERO external CDNs).
     * Supports touch drag-to-orbit, two-finger pinch zoom, mouse drag & wheel zoom, Blinn-Phong
     * key/fill/rim lighting, specular highlights, glass transparency, emissive neon glow halos,
     * floor grid, contact shadow, and wireframe inspection mode.
     */
    fun buildHtml(initialPayloadJson: String): String {
        val safeJson = initialPayloadJson.replace("</", "<\\/")
        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no" />
<style>
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%; overflow: hidden;
    background: #0D111A; touch-action: none; user-select: none; -webkit-user-select: none;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
  }
  canvas { display: block; width: 100%; height: 100%; cursor: grab; }
  canvas:active { cursor: grabbing; }
  #hint {
    position: fixed; left: 10px; bottom: 8px; font-size: 11px; letter-spacing: 0.2px;
    color: rgba(255,255,255,0.58); pointer-events: none;
    text-shadow: 0 1px 4px rgba(0,0,0,0.45);
  }
</style>
</head>
<body>
<canvas id="c"></canvas>
<div id="hint">Drag to rotate · Pinch / scroll to zoom</div>
<script>
(function() {
  const canvas = document.getElementById('c');
  const ctx = canvas.getContext('2d');
  const hint = document.getElementById('hint');
  let W = 320, H = 240, DPR = Math.min(window.devicePixelRatio || 1, 2);

  let state = $safeJson;
  let yaw = 0.68, pitch = 0.36, dist = 6.2;
  let targetY = 0.65;
  let autoYawSpeed = 0.0065;
  let dragging = false, lastX = 0, lastY = 0;
  let pinchDist0 = 0, dist0 = dist;
  let geomCache = { tris: [], glowPoints: [], shadowRadius: 1.5, shadowCx: 0, shadowCz: 0 };

  function resize() {
    W = window.innerWidth || 320;
    H = window.innerHeight || 240;
    DPR = Math.min(window.devicePixelRatio || 1, 2);
    canvas.width = Math.round(W * DPR);
    canvas.height = Math.round(H * DPR);
    ctx.setTransform(DPR, 0, 0, DPR, 0, 0);
  }
  window.addEventListener('resize', resize);
  resize();

  function hexToRgb(hex) {
    const clean = (hex || '#88A4FF').replace('#', '');
    const n = parseInt(clean.length === 3 ? clean.split('').map(c => c+c).join('') : clean, 16);
    if (isNaN(n)) return [120, 150, 220];
    return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
  }

  function norm(x, y, z) {
    const l = Math.hypot(x, y, z) || 1;
    return [x / l, y / l, z / l];
  }

  // Primitive generators returning array of triangles [ [x,y,z], [x,y,z], [x,y,z] ]
  function mkBox() {
    const h = 0.5;
    const F = [
      [[-h,-h,h],[h,-h,h],[h,h,h],[-h,h,h]],
      [[h,-h,-h],[-h,-h,-h],[-h,h,-h],[h,h,-h]],
      [[h,-h,h],[h,-h,-h],[h,h,-h],[h,h,h]],
      [[-h,-h,-h],[-h,-h,h],[-h,h,h],[-h,h,-h]],
      [[-h,h,h],[h,h,h],[h,h,-h],[-h,h,-h]],
      [[-h,-h,-h],[h,-h,-h],[h,-h,h],[-h,-h,h]]
    ];
    const t = [];
    for (const q of F) { t.push([q[0],q[1],q[2]], [q[0],q[2],q[3]]); }
    return t;
  }

  function mkWedge() {
    const h = 0.5;
    return [
      [[-h,-h,-h],[h,-h,-h],[h,-h,h]], [[-h,-h,-h],[h,-h,h],[-h,-h,h]],
      [[h,-h,-h],[-h,-h,-h],[-h,h,-h]], [[h,-h,-h],[-h,h,-h],[h,h,-h]],
      [[-h,h,-h],[-h,-h,h],[h,-h,h]], [[-h,h,-h],[h,-h,h],[h,h,-h]],
      [[-h,-h,-h],[-h,-h,h],[-h,h,-h]], [[h,-h,h],[h,-h,-h],[h,h,-h]]
    ];
  }

  function mkCyl(segs) {
    const r = 0.5, h = 0.5, t = [];
    for (let i = 0; i < segs; i++) {
      const a0 = i / segs * Math.PI * 2, a1 = (i + 1) / segs * Math.PI * 2;
      const c0 = Math.cos(a0)*r, s0 = Math.sin(a0)*r, c1 = Math.cos(a1)*r, s1 = Math.sin(a1)*r;
      t.push([[c0,-h,s0],[c0,h,s0],[c1,h,s1]], [[c0,-h,s0],[c1,h,s1],[c1,-h,s1]]);
      t.push([[0,h,0],[c1,h,s1],[c0,h,s0]]);
      t.push([[0,-h,0],[c0,-h,s0],[c1,-h,s1]]);
    }
    return t;
  }

  function mkCone(segs) {
    const r = 0.5, h = 0.5, t = [];
    for (let i = 0; i < segs; i++) {
      const a0 = i / segs * Math.PI * 2, a1 = (i + 1) / segs * Math.PI * 2;
      const c0 = Math.cos(a0)*r, s0 = Math.sin(a0)*r, c1 = Math.cos(a1)*r, s1 = Math.sin(a1)*r;
      t.push([[c0,-h,s0],[0,h,0],[c1,-h,s1]]);
      t.push([[0,-h,0],[c0,-h,s0],[c1,-h,s1]]);
    }
    return t;
  }

  function mkSphere(rings, segs) {
    const r = 0.5, t = [];
    for (let la = 0; la < rings; la++) {
      const t0 = la / rings * Math.PI, t1 = (la + 1) / rings * Math.PI;
      for (let lo = 0; lo < segs; lo++) {
        const p0 = lo / segs * Math.PI * 2, p1 = (lo + 1) / segs * Math.PI * 2;
        const a = [Math.cos(p0)*Math.sin(t0)*r, Math.cos(t0)*r, Math.sin(p0)*Math.sin(t0)*r];
        const b = [Math.cos(p1)*Math.sin(t0)*r, Math.cos(t0)*r, Math.sin(p1)*Math.sin(t0)*r];
        const c = [Math.cos(p1)*Math.sin(t1)*r, Math.cos(t1)*r, Math.sin(p1)*Math.sin(t1)*r];
        const d = [Math.cos(p0)*Math.sin(t1)*r, Math.cos(t1)*r, Math.sin(p0)*Math.sin(t1)*r];
        if (la > 0) t.push([a,b,c]);
        if (la < rings - 1) t.push([a,c,d]);
      }
    }
    return t;
  }

  function mkTorus(maj, min, R, r) {
    const t = [];
    for (let i = 0; i < maj; i++) {
      const u0 = i / maj * Math.PI * 2, u1 = (i + 1) / maj * Math.PI * 2;
      for (let j = 0; j < min; j++) {
        const v0 = j / min * Math.PI * 2, v1 = (j + 1) / min * Math.PI * 2;
        const pt = (u, v) => [(R + r*Math.cos(v))*Math.cos(u), r*Math.sin(v), (R + r*Math.cos(v))*Math.sin(u)];
        const a = pt(u0,v0), b = pt(u1,v0), c = pt(u1,v1), d = pt(u0,v1);
        t.push([a,d,c], [a,c,b]);
      }
    }
    return t;
  }

  function mkCapsule(segs) {
    const r = 0.28, hc = 0.22, prof = [];
    for (let i = 0; i <= 3; i++) {
      const a = i / 3 * Math.PI * 0.5;
      prof.push([Math.cos(a)*r, hc + Math.sin(a)*r]);
    }
    for (let i = 0; i <= 3; i++) {
      const a = i / 3 * Math.PI * 0.5;
      prof.push([Math.sin(a)*r, -hc - Math.cos(a)*r]);
    }
    const t = [];
    for (let row = 0; row < prof.length - 1; row++) {
      const [r0, y0] = prof[row], [r1, y1] = prof[row + 1];
      for (let s = 0; s < segs; s++) {
        const a0 = s / segs * Math.PI * 2, a1 = (s + 1) / segs * Math.PI * 2;
        const p0 = [Math.cos(a0)*r0, y0, Math.sin(a0)*r0];
        const p1 = [Math.cos(a1)*r0, y0, Math.sin(a1)*r0];
        const p2 = [Math.cos(a1)*r1, y1, Math.sin(a1)*r1];
        const p3 = [Math.cos(a0)*r1, y1, Math.sin(a0)*r1];
        t.push([p0,p1,p2], [p0,p2,p3]);
      }
    }
    return t;
  }

  const PRIM_CACHE = {
    box: mkBox(),
    wedge: mkWedge(),
    cylinder: mkCyl(14),
    cone: mkCone(14),
    sphere: mkSphere(8, 12),
    torus: mkTorus(14, 7, 0.34, 0.16),
    capsule: mkCapsule(10)
  };

  function xformPt(p, sx, sy, sz, cx, sxR, cy, syR, cz, szR, px, py, pz) {
    let x = p[0] * sx, y = p[1] * sy, z = p[2] * sz;
    let y1 = y * cx - z * sxR, z1 = y * sxR + z * cx;
    let x2 = x * cy + z1 * syR, z2 = -x * syR + z1 * cy;
    let x3 = x2 * cz - y1 * szR, y3 = x2 * szR + y1 * cz;
    return [x3 + px, y3 + py, z2 + pz];
  }

  function rebuildGeometry() {
    const tris = [];
    const glowPoints = [];
    let minX = 1e9, maxX = -1e9, minY = 1e9, maxY = -1e9, minZ = 1e9, maxZ = -1e9;
    function expand(p) {
      if (p[0] < minX) minX = p[0]; if (p[0] > maxX) maxX = p[0];
      if (p[1] < minY) minY = p[1]; if (p[1] > maxY) maxY = p[1];
      if (p[2] < minZ) minZ = p[2]; if (p[2] > maxZ) maxZ = p[2];
    }

    if (state.imported && state.imported.v && state.imported.i) {
      const imp = state.imported;
      const v = imp.v, idx = imp.i;
      const rgb = hexToRgb(imp.color);
      for (let k = 0; k < idx.length; k += 3) {
        const a = idx[k]*3, b = idx[k+1]*3, c = idx[k+2]*3;
        const p0 = [v[a], v[a+1], v[a+2]];
        const p1 = [v[b], v[b+1], v[b+2]];
        const p2 = [v[c], v[c+1], v[c+2]];
        expand(p0); expand(p1); expand(p2);
        const ux = p1[0]-p0[0], uy = p1[1]-p0[1], uz = p1[2]-p0[2];
        const vx = p2[0]-p0[0], vy = p2[1]-p0[1], vz = p2[2]-p0[2];
        const n = norm(uy*vz - uz*vy, uz*vx - ux*vz, ux*vy - uy*vx);
        tris.push({
          p0, p1, p2, n, rgb,
          rough: imp.rough, metal: imp.metal, emissive: imp.emissive,
          opacity: imp.opacity, mat: imp.mat, twoSided: true, selected: false
        });
      }
    }

    for (const part of (state.parts || [])) {
      const prim = PRIM_CACHE[part.shape] || PRIM_CACHE.box;
      const rx = part.rx * Math.PI / 180, ry = part.ry * Math.PI / 180, rz = part.rz * Math.PI / 180;
      const cx = Math.cos(rx), sxR = Math.sin(rx);
      const cy = Math.cos(ry), syR = Math.sin(ry);
      const cz = Math.cos(rz), szR = Math.sin(rz);
      const rgb = hexToRgb(part.color);

      if (part.emissive > 0.25) {
        glowPoints.push({
          p: [part.px, part.py, part.pz],
          rgb,
          radius: Math.max(part.sx, part.sy, part.sz) * 0.72,
          strength: part.emissive
        });
      }

      for (const f of prim) {
        const p0 = xformPt(f[0], part.sx, part.sy, part.sz, cx, sxR, cy, syR, cz, szR, part.px, part.py, part.pz);
        const p1 = xformPt(f[1], part.sx, part.sy, part.sz, cx, sxR, cy, syR, cz, szR, part.px, part.py, part.pz);
        const p2 = xformPt(f[2], part.sx, part.sy, part.sz, cx, sxR, cy, syR, cz, szR, part.px, part.py, part.pz);
        expand(p0); expand(p1); expand(p2);
        const ux = p1[0]-p0[0], uy = p1[1]-p0[1], uz = p1[2]-p0[2];
        const vx = p2[0]-p0[0], vy = p2[1]-p0[1], vz = p2[2]-p0[2];
        const n = norm(uy*vz - uz*vy, uz*vx - ux*vz, ux*vy - uy*vx);
        tris.push({
          p0, p1, p2, n, rgb,
          rough: part.rough, metal: part.metal, emissive: part.emissive,
          opacity: part.opacity, mat: part.mat, twoSided: false, selected: !!part.selected
        });
      }
    }

    if (minX < 1e8) {
      targetY = (minY + maxY) * 0.45;
      geomCache.shadowRadius = Math.max(0.8, Math.hypot(maxX - minX, maxZ - minZ) * 0.42);
      geomCache.shadowCx = (minX + maxX) * 0.5;
      geomCache.shadowCz = (minZ + maxZ) * 0.5;
    } else {
      targetY = 0.65;
      geomCache.shadowRadius = 1.4;
      geomCache.shadowCx = 0; geomCache.shadowCz = 0;
    }
    geomCache.tris = tris;
    geomCache.glowPoints = glowPoints;
    hint.style.color = state.lighting.darkBg ? 'rgba(255,255,255,0.58)' : 'rgba(18,26,40,0.62)';
  }

  function camBasis() {
    const cp = Math.cos(pitch), sp = Math.sin(pitch);
    const cy = Math.cos(yaw), sy = Math.sin(yaw);
    const camPos = [sy * cp * dist, targetY + sp * dist, cy * cp * dist];
    const fwd = norm(-camPos[0], targetY - camPos[1], -camPos[2]);
    // Right = normalize(cross(fwd, [0,1,0]))
    const right = norm(-fwd[2], 0, fwd[0]);
    const up = [
      right[1]*fwd[2] - right[2]*fwd[1],
      right[2]*fwd[0] - right[0]*fwd[2],
      right[0]*fwd[1] - right[1]*fwd[0]
    ];
    return { camPos, fwd, right, up };
  }

  function project(pt, b, focal) {
    const dx = pt[0] - b.camPos[0], dy = pt[1] - b.camPos[1], dz = pt[2] - b.camPos[2];
    const cx = dx*b.right[0] + dy*b.right[1] + dz*b.right[2];
    const cy = dx*b.up[0] + dy*b.up[1] + dz*b.up[2];
    const cz = dx*b.fwd[0] + dy*b.fwd[1] + dz*b.fwd[2];
    if (cz < 0.15) return null;
    const s = focal / cz;
    return [W * 0.5 + cx * s, H * 0.5 - cy * s, cz];
  }

  function dot(a, b) { return a[0]*b[0] + a[1]*b[1] + a[2]*b[2]; }

  function render() {
    if (state.autoRotate && !dragging) yaw += autoYawSpeed;
    const L = state.lighting;
    const grad = ctx.createLinearGradient(0, 0, 0, H);
    grad.addColorStop(0, L.bgTop);
    grad.addColorStop(1, L.bgBottom);
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, W, H);

    const b = camBasis();
    const focal = Math.min(W, H) * 1.12;

    // Perspective floor grid
    if (state.showGrid) {
      ctx.save();
      ctx.strokeStyle = L.grid;
      ctx.lineWidth = 1;
      const extent = 4;
      for (let i = -extent; i <= extent; i++) {
        ctx.globalAlpha = i === 0 ? 0.65 : 0.34;
        const a1 = project([i, 0, -extent], b, focal), a2 = project([i, 0, extent], b, focal);
        if (a1 && a2) { ctx.beginPath(); ctx.moveTo(a1[0], a1[1]); ctx.lineTo(a2[0], a2[1]); ctx.stroke(); }
        const b1 = project([-extent, 0, i], b, focal), b2 = project([extent, 0, i], b, focal);
        if (b1 && b2) { ctx.beginPath(); ctx.moveTo(b1[0], b1[1]); ctx.lineTo(b2[0], b2[1]); ctx.stroke(); }
      }
      ctx.restore();
    }

    // Soft contact shadow ellipse on y = 0.005
    if (state.showShadow && geomCache.tris.length > 0) {
      const center = project([geomCache.shadowCx, 0.005, geomCache.shadowCz], b, focal);
      const edge = project([geomCache.shadowCx + geomCache.shadowRadius, 0.005, geomCache.shadowCz], b, focal);
      if (center && edge) {
        const rx = Math.max(18, Math.abs(edge[0] - center[0]));
        const ry = Math.max(10, rx * Math.max(0.24, Math.abs(Math.sin(pitch)) * 0.78));
        ctx.save();
        ctx.translate(center[0], center[1]);
        ctx.scale(1, ry / rx);
        const sg = ctx.createRadialGradient(0, 0, rx * 0.12, 0, 0, rx);
        sg.addColorStop(0, L.darkBg ? 'rgba(0,0,0,0.52)' : 'rgba(22,36,60,0.26)');
        sg.addColorStop(1, 'rgba(0,0,0,0)');
        ctx.fillStyle = sg;
        ctx.beginPath();
        ctx.arc(0, 0, rx, 0, Math.PI * 2);
        ctx.fill();
        ctx.restore();
      }
    }

    // Lights
    const keyDir = norm(0.55, 0.85, 0.62);
    const fillDir = norm(-0.78, 0.35, -0.35);
    const rimDir = norm(-0.2, 0.45, -0.92);
    const keyRgb = hexToRgb(L.key), fillRgb = hexToRgb(L.fill), rimRgb = hexToRgb(L.rim);
    const viewDir = norm(-b.fwd[0], -b.fwd[1], -b.fwd[2]);

    const drawList = [];
    for (const tri of geomCache.tris) {
      const s0 = project(tri.p0, b, focal);
      const s1 = project(tri.p1, b, focal);
      const s2 = project(tri.p2, b, focal);
      if (!s0 || !s1 || !s2) continue;

      const area2 = (s1[0]-s0[0])*(s2[1]-s0[1]) - (s1[1]-s0[1])*(s2[0]-s0[0]);
      if (!state.wireframe && !tri.twoSided && tri.opacity >= 0.99 && area2 > 0) continue;

      let n = tri.n;
      if (tri.twoSided && dot(n, viewDir) < 0) n = [-n[0], -n[1], -n[2]];

      const depth = (s0[2] + s1[2] + s2[2]) / 3;
      drawList.push({ s0, s1, s2, depth, n, tri });
    }

    drawList.sort((a, c) => c.depth - a.depth);

    for (const item of drawList) {
      const { s0, s1, s2, n, tri } = item;
      ctx.beginPath();
      ctx.moveTo(s0[0], s0[1]);
      ctx.lineTo(s1[0], s1[1]);
      ctx.lineTo(s2[0], s2[1]);
      ctx.closePath();

      if (state.wireframe) {
        ctx.strokeStyle = tri.selected ? '#FFD740' : (L.darkBg ? '#66D9FF' : '#1E4DB7');
        ctx.lineWidth = tri.selected ? 1.5 : 0.85;
        ctx.stroke();
        continue;
      }

      const dKey = Math.max(0, dot(n, keyDir));
      const dFill = Math.max(0, dot(n, fillDir));
      const dRim = Math.pow(Math.max(0, 1 - Math.abs(dot(n, viewDir))), 2.2) * (0.4 + 0.6 * Math.max(0, dot(n, rimDir)));

      // Blinn-Phong specular highlight
      const hVec = norm(keyDir[0] + viewDir[0], keyDir[1] + viewDir[1], keyDir[2] + viewDir[2]);
      const shininess = 4 + (1 - tri.rough) * 60;
      const specStrength = (0.15 + tri.metal * 0.72) * (1.0 - tri.rough * 0.78);
      const spec = Math.pow(Math.max(0, dot(n, hVec)), shininess) * specStrength * L.intensity;

      let texMod = 1.0;
      if (tri.mat === 'wood') texMod = 0.90 + 0.14 * Math.sin(tri.p0[0] * 14 + tri.p0[2] * 9);
      else if (tri.mat === 'stone') texMod = 0.88 + 0.12 * Math.sin(tri.p0[0] * 21) * Math.cos(tri.p0[1] * 19);

      const baseR = tri.rgb[0] * texMod, baseG = tri.rgb[1] * texMod, baseB = tri.rgb[2] * texMod;
      const amb = L.ambient;
      const kd = dKey * L.intensity * 0.88;
      const fd = dFill * 0.34;
      const em = tri.emissive * 1.15;

      const r = Math.min(255, Math.round(baseR * (amb + em) + (baseR * (1 - tri.metal * 0.35) + keyRgb[0] * tri.metal * 0.35) * (keyRgb[0]/255) * kd + baseR * (fillRgb[0]/255) * fd + rimRgb[0] * dRim * 0.55 + keyRgb[0] * spec));
      const g = Math.min(255, Math.round(baseG * (amb + em) + (baseG * (1 - tri.metal * 0.35) + keyRgb[1] * tri.metal * 0.35) * (keyRgb[1]/255) * kd + baseG * (fillRgb[1]/255) * fd + rimRgb[1] * dRim * 0.55 + keyRgb[1] * spec));
      const bl = Math.min(255, Math.round(baseB * (amb + em) + (baseB * (1 - tri.metal * 0.35) + keyRgb[2] * tri.metal * 0.35) * (keyRgb[2]/255) * kd + baseB * (fillRgb[2]/255) * fd + rimRgb[2] * dRim * 0.55 + keyRgb[2] * spec));

      ctx.globalAlpha = tri.opacity;
      ctx.fillStyle = `rgb(${'$'}{r},${'$'}{g},${'$'}{bl})`;
      ctx.fill();
      if (tri.selected) {
        ctx.strokeStyle = 'rgba(255, 224, 102, 0.9)';
        ctx.lineWidth = 1.25;
        ctx.stroke();
      } else if (tri.opacity >= 0.98) {
        ctx.strokeStyle = `rgb(${'$'}{r},${'$'}{g},${'$'}{bl})`;
        ctx.lineWidth = 0.55;
        ctx.stroke();
      } else {
        ctx.strokeStyle = 'rgba(220,242,255,0.45)';
        ctx.lineWidth = 0.7;
        ctx.stroke();
      }
      ctx.globalAlpha = 1;
    }

    // Additive emissive neon glow halos
    if (!state.wireframe && geomCache.glowPoints.length > 0) {
      ctx.save();
      ctx.globalCompositeOperation = 'lighter';
      for (const gp of geomCache.glowPoints) {
        const sc = project(gp.p, b, focal);
        if (!sc) continue;
        const rad = Math.max(14, Math.min(95, (gp.radius * focal / sc[2]) * 1.15));
        const g = ctx.createRadialGradient(sc[0], sc[1], 1, sc[0], sc[1], rad);
        const alpha = Math.min(0.45, gp.strength * 0.38);
        g.addColorStop(0, `rgba(${'$'}{gp.rgb[0]},${'$'}{gp.rgb[1]},${'$'}{gp.rgb[2]},${'$'}{alpha})`);
        g.addColorStop(1, `rgba(${'$'}{gp.rgb[0]},${'$'}{gp.rgb[1]},${'$'}{gp.rgb[2]},0)`);
        ctx.fillStyle = g;
        ctx.beginPath();
        ctx.arc(sc[0], sc[1], rad, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.restore();
    }

    requestAnimationFrame(render);
  }

  // Empty-state placeholder pedestal
  if ((!state.parts || state.parts.length === 0) && !state.imported) {
    state.parts = [];
  }

  // Pointer & touch orbit + pinch zoom
  canvas.addEventListener('pointerdown', (e) => {
    dragging = true; lastX = e.clientX; lastY = e.clientY;
    canvas.setPointerCapture && canvas.setPointerCapture(e.pointerId);
  });
  canvas.addEventListener('pointermove', (e) => {
    if (!dragging) return;
    const dx = e.clientX - lastX, dy = e.clientY - lastY;
    lastX = e.clientX; lastY = e.clientY;
    yaw -= dx * 0.011;
    pitch = Math.max(-0.35, Math.min(1.42, pitch + dy * 0.009));
  });
  const endDrag = () => { dragging = false; };
  canvas.addEventListener('pointerup', endDrag);
  canvas.addEventListener('pointercancel', endDrag);

  canvas.addEventListener('wheel', (e) => {
    e.preventDefault();
    dist = Math.max(2.6, Math.min(13.5, dist + e.deltaY * 0.005));
  }, { passive: false });

  canvas.addEventListener('touchstart', (e) => {
    if (e.touches.length === 2) {
      dragging = false;
      pinchDist0 = Math.hypot(
        e.touches[0].clientX - e.touches[1].clientX,
        e.touches[0].clientY - e.touches[1].clientY
      );
      dist0 = dist;
    }
  }, { passive: true });
  canvas.addEventListener('touchmove', (e) => {
    if (e.touches.length === 2 && pinchDist0 > 10) {
      const d = Math.hypot(
        e.touches[0].clientX - e.touches[1].clientX,
        e.touches[0].clientY - e.touches[1].clientY
      );
      dist = Math.max(2.6, Math.min(13.5, dist0 * (pinchDist0 / d)));
    }
  }, { passive: true });

  window.velaApplyState = function(nextState) {
    state = nextState;
    rebuildGeometry();
  };
  window.velaResetCamera = function() {
    yaw = 0.68; pitch = 0.36; dist = 6.2;
  };
  window.velaZoom = function(delta) {
    dist = Math.max(2.6, Math.min(13.5, dist + delta));
  };

  rebuildGeometry();
  requestAnimationFrame(render);
})();
</script>
</body>
</html>
        """.trimIndent()
    }
}
