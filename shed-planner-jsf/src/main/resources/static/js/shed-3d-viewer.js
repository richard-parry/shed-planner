import * as THREE from '/webjars/three/0.167.1/build/three.module.min.js';

const INSTANCES = new Map();
const HUMAN_HEIGHT_M = 1.75;
const ROOF_LIFT_M = 0.85;
const WALL_SHELL_THICKNESS = 0.032;
const WALL_LINING_THICKNESS = 0.015;
const HINT_HIDE_MS = 1600;

function hasWebGL() {
  try {
    const canvas = document.createElement('canvas');
    return !!(
      window.WebGLRenderingContext &&
      (canvas.getContext('webgl2') || canvas.getContext('webgl'))
    );
  } catch (e) {
    return false;
  }
}

function makeWoodTexture(baseHex, verticalRibs) {
  const canvas = document.createElement('canvas');
  canvas.width = 256;
  canvas.height = 256;
  const ctx = canvas.getContext('2d');
  ctx.fillStyle = baseHex || '#d6ab7c';
  ctx.fillRect(0, 0, 256, 256);
  ctx.strokeStyle = 'rgba(0, 0, 0, 0.16)';
  ctx.lineWidth = 2;
  if (verticalRibs) {
    for (let x = 0; x < 256; x += 24) {
      ctx.beginPath();
      ctx.moveTo(x, 0);
      ctx.lineTo(x, 256);
      ctx.stroke();
      ctx.fillStyle = 'rgba(255,255,255,0.06)';
      ctx.fillRect(x + 2, 0, 8, 256);
    }
  } else {
    for (let y = 0; y < 256; y += 22) {
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(256, y);
      ctx.stroke();
      ctx.fillStyle = 'rgba(255,255,255,0.05)';
      ctx.fillRect(0, y + 2, 256, 6);
    }
  }
  const tex = new THREE.CanvasTexture(canvas);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  tex.repeat.set(2, 2);
  return tex;
}

function addBox(parent, w, h, d, x, y, z, mat) {
  const geo = new THREE.BoxGeometry(Math.max(0.005, w), Math.max(0.005, h), Math.max(0.005, d));
  const mesh = new THREE.Mesh(geo, mat);
  mesh.position.set(x, y, z);
  mesh.castShadow = true;
  mesh.receiveShadow = true;
  parent.add(mesh);
  return mesh;
}

function addBeamBetween(parent, p1, p2, thickX, thickY, mat) {
  const dir = new THREE.Vector3().subVectors(p2, p1);
  const len = dir.length();
  if (len < 0.01) {
    return null;
  }
  const geo = new THREE.BoxGeometry(thickX, thickY, len);
  const mesh = new THREE.Mesh(geo, mat);
  const mid = new THREE.Vector3().addVectors(p1, p2).multiplyScalar(0.5);
  mesh.position.copy(mid);
  mesh.lookAt(p2);
  mesh.castShadow = true;
  mesh.receiveShadow = true;
  parent.add(mesh);
  return mesh;
}

function wallFrameHeightAt(leftH, rightH, wallLen, x) {
  if (wallLen <= 0 || Math.abs(rightH - leftH) < 0.001) {
    return leftH;
  }
  const t = Math.max(0, Math.min(1, x / wallLen));
  return leftH + t * (rightH - leftH);
}

function computeWallProfiles(geom) {
  const d = geom.dimensions;
  const r = geom.roof;
  const low = d.eavesHeightMeters;
  const high = low + r.riseMeters;
  const frontLen = d.frontOnLengthWall ? d.lengthMeters : d.widthMeters;
  const sideLen = d.frontOnLengthWall ? d.widthMeters : d.lengthMeters;
  const isLean = (r.roofType || '').toLowerCase().includes('lean');

  if (!r.monoPitch) {
    return {
      FRONT: { len: frontLen, leftH: low, rightH: low },
      BACK: { len: frontLen, leftH: low, rightH: low },
      LEFT_SIDE: { len: sideLen, leftH: low, rightH: low },
      RIGHT_SIDE: { len: sideLen, leftH: low, rightH: low },
    };
  }
  if (d.frontOnLengthWall) {
    if (r.slopeAlongLength) {
      return {
        FRONT: { len: frontLen, leftH: high, rightH: low },
        BACK: { len: frontLen, leftH: low, rightH: high },
        LEFT_SIDE: { len: sideLen, leftH: high, rightH: high },
        RIGHT_SIDE: { len: sideLen, leftH: low, rightH: low },
      };
    }
    return isLean
      ? {
          FRONT: { len: frontLen, leftH: low, rightH: low },
          BACK: { len: frontLen, leftH: high, rightH: high },
          LEFT_SIDE: { len: sideLen, leftH: high, rightH: low },
          RIGHT_SIDE: { len: sideLen, leftH: low, rightH: high },
        }
      : {
          FRONT: { len: frontLen, leftH: high, rightH: high },
          BACK: { len: frontLen, leftH: low, rightH: low },
          LEFT_SIDE: { len: sideLen, leftH: low, rightH: high },
          RIGHT_SIDE: { len: sideLen, leftH: high, rightH: low },
        };
  }
  if (r.slopeAlongLength) {
    return {
      FRONT: { len: frontLen, leftH: high, rightH: high },
      BACK: { len: frontLen, leftH: low, rightH: low },
      LEFT_SIDE: { len: sideLen, leftH: low, rightH: high },
      RIGHT_SIDE: { len: sideLen, leftH: high, rightH: low },
    };
  }
  return {
    FRONT: { len: frontLen, leftH: high, rightH: low },
    BACK: { len: frontLen, leftH: low, rightH: high },
    LEFT_SIDE: { len: sideLen, leftH: high, rightH: high },
    RIGHT_SIDE: { len: sideLen, leftH: low, rightH: low },
  };
}

function computeMonoPitchTilt(profiles, slopeAlongZ, rise, slopeSpan) {
  const angle = Math.atan2(rise, Math.max(0.5, slopeSpan));
  if (slopeAlongZ) {
    const frontHigher = profiles.FRONT.leftH > profiles.BACK.leftH;
    return { axis: 'x', rotation: frontHigher ? -angle : angle, angle };
  }
  const rightHigher = profiles.RIGHT_SIDE.leftH > profiles.LEFT_SIDE.leftH;
  return { axis: 'z', rotation: rightHigher ? angle : -angle, angle };
}

function computeMonoPitchRoofPlacement(profiles, slopeAlongZ, rise, slopeSpan, over, isLean) {
  const tilt = computeMonoPitchTilt(profiles, slopeAlongZ, rise, slopeSpan);
  const overAlongSlope = over / Math.cos(tilt.angle);
  const slopeLen = Math.hypot(slopeSpan, rise) + (isLean ? overAlongSlope : overAlongSlope * 2);
  const frontHigher = profiles.FRONT.leftH > profiles.BACK.leftH;
  const rightHigher = profiles.RIGHT_SIDE.leftH > profiles.LEFT_SIDE.leftH;
  const shiftX = isLean && !slopeAlongZ ? (rightHigher ? -over / 2 : over / 2) : 0;
  const shiftZ = isLean && slopeAlongZ ? (frontHigher ? -over / 2 : over / 2) : 0;
  const shiftY = isLean ? -(over / 2) * Math.tan(tilt.angle) : 0;
  return { tilt, slopeLen, shiftX, shiftZ, shiftY };
}

function createWallGroupTransform(face, frontLen, sideLen) {
  const g = new THREE.Group();
  const halfF = frontLen / 2;
  const halfS = sideLen / 2;
  if (face === 'FRONT') {
    g.position.set(-halfF, 0, halfS);
    g.rotation.y = 0;
  } else if (face === 'BACK') {
    g.position.set(halfF, 0, -halfS);
    g.rotation.y = Math.PI;
  } else if (face === 'LEFT_SIDE') {
    g.position.set(-halfF, 0, -halfS);
    g.rotation.y = -Math.PI / 2;
  } else {
    g.position.set(halfF, 0, halfS);
    g.rotation.y = Math.PI / 2;
  }
  return g;
}

class ShedViewer {
  constructor(root) {
    this.root = root;
    this.canvasHost = root.querySelector('[data-role="canvas-host"]');
    this.hintEl = root.querySelector('[data-role="zoom-hint"]');
    this.fallbackEl = root.querySelector('[data-role="webgl-fallback"]');
    this.geometry = null;
    this.xray = false;
    this.liftRoof = false;
    this.openDoor = false;
    this.showScale = false;
    this.doorProgress = 0;
    this.roofLiftCurrent = 0;
    this.hintTimer = null;

    this.shellMaterials = [];
    this.doorPivots = [];
    this.roofGroup = null;
    this.scaleFigure = null;
    this.shedRoot = new THREE.Group();

    this.theta = 0.78;
    this.phi = 1.15;
    this.radius = 6.2;
    this.target = new THREE.Vector3(0, 1.1, 0);
    this.goalTheta = this.theta;
    this.goalPhi = this.phi;
    this.goalRadius = this.radius;
    this.goalTarget = this.target.clone();
    this.isDragging = false;
    this.isPanning = false;
    this.lastX = 0;
    this.lastY = 0;
    this.webglReady = false;
    this.disposed = false;
    this.resizeObserver = null;

    this.initScene();
  }

  initScene() {
    if (!this.canvasHost || !hasWebGL()) {
      this.markUnavailable();
      return;
    }
    try {
      this.renderer = new THREE.WebGLRenderer({ antialias: true, alpha: false });
      this.renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
      this.renderer.shadowMap.enabled = true;
      this.renderer.shadowMap.type = THREE.PCFSoftShadowMap;
      this.renderer.toneMapping = THREE.ACESFilmicToneMapping;
      this.renderer.toneMappingExposure = 1.05;
      this.canvasHost.innerHTML = '';
      this.canvasHost.appendChild(this.renderer.domElement);

      this.scene = new THREE.Scene();
      this.scene.background = new THREE.Color('#eaf1f6');
      this.scene.fog = new THREE.Fog('#eaf1f6', 18, 42);

      this.camera = new THREE.PerspectiveCamera(42, 1.6, 0.1, 80);

      const hemi = new THREE.HemisphereLight('#f8fbff', '#6c7c66', 0.9);
      this.scene.add(hemi);

      const sun = new THREE.DirectionalLight('#fff8eb', 1.35);
      sun.position.set(8, 12, 7);
      sun.castShadow = true;
      sun.shadow.mapSize.width = 1024;
      sun.shadow.mapSize.height = 1024;
      sun.shadow.camera.near = 1;
      sun.shadow.camera.far = 36;
      const d = 8;
      sun.shadow.camera.left = -d;
      sun.shadow.camera.right = d;
      sun.shadow.camera.top = d;
      sun.shadow.camera.bottom = -d;
      this.scene.add(sun);

      const fill = new THREE.DirectionalLight('#cfe2f3', 0.45);
      fill.position.set(-6, 5, -5);
      this.scene.add(fill);

      const ground = new THREE.Mesh(
        new THREE.CircleGeometry(18, 48),
        new THREE.MeshStandardMaterial({ color: '#dbe4d7', roughness: 0.95 })
      );
      ground.rotation.x = -Math.PI / 2;
      ground.position.y = -0.005;
      ground.receiveShadow = true;
      this.scene.add(ground);

      const grid = new THREE.GridHelper(16, 16, '#9fb3c8', '#c6d2dc');
      grid.position.y = 0.0;
      this.scene.add(grid);

      this.scene.add(this.shedRoot);

      this.bindControls(this.renderer.domElement);
      this.handleResize();
      if (window.ResizeObserver) {
        this.resizeObserver = new ResizeObserver(() => this.handleResize());
        this.resizeObserver.observe(this.canvasHost);
      }
      this.webglReady = true;
      this.animate();
    } catch (e) {
      this.markUnavailable();
    }
  }

  markUnavailable() {
    this.webglReady = false;
    this.root.setAttribute('data-webgl-unavailable', 'true');
    if (this.fallbackEl) {
      this.fallbackEl.hidden = false;
    }
    this.switchTab('front');
  }

  bindControls(el) {
    el.addEventListener('pointerdown', (e) => {
      this.isDragging = true;
      this.isPanning = e.button === 2 || e.shiftKey;
      this.lastX = e.clientX;
      this.lastY = e.clientY;
      el.setPointerCapture(e.pointerId);
    });
    el.addEventListener('pointermove', (e) => {
      if (!this.isDragging) {
        return;
      }
      const dx = e.clientX - this.lastX;
      const dy = e.clientY - this.lastY;
      this.lastX = e.clientX;
      this.lastY = e.clientY;
      if (this.isPanning) {
        const panScale = this.goalRadius * 0.0014;
        const right = new THREE.Vector3(Math.cos(this.theta), 0, -Math.sin(this.theta));
        this.goalTarget.addScaledVector(right, -dx * panScale);
        this.goalTarget.y = Math.max(0.2, Math.min(4.0, this.goalTarget.y + dy * panScale));
      } else {
        this.goalTheta -= dx * 0.0075;
        this.goalPhi = Math.max(0.12, Math.min(1.48, this.goalPhi - dy * 0.0065));
      }
    });
    const endDrag = () => {
      this.isDragging = false;
      this.isPanning = false;
    };
    el.addEventListener('pointerup', endDrag);
    el.addEventListener('pointercancel', endDrag);
    el.addEventListener('contextmenu', (e) => e.preventDefault());

    el.addEventListener(
      'wheel',
      (e) => {
        if (e.ctrlKey || e.metaKey) {
          e.preventDefault();
          const factor = e.deltaY > 0 ? 1.12 : 0.89;
          this.goalRadius = Math.max(2.2, Math.min(24, this.goalRadius * factor));
        } else {
          this.showZoomHint();
        }
      },
      { passive: false }
    );
  }

  showZoomHint() {
    if (!this.hintEl) {
      return;
    }
    this.hintEl.classList.add('is-visible');
    if (this.hintTimer) {
      clearTimeout(this.hintTimer);
    }
    this.hintTimer = setTimeout(() => {
      this.hintEl.classList.remove('is-visible');
    }, HINT_HIDE_MS);
  }

  handleResize() {
    if (!this.renderer || !this.canvasHost) {
      return;
    }
    const w = this.canvasHost.clientWidth || 560;
    const h = this.canvasHost.clientHeight || 360;
    this.camera.aspect = w / Math.max(1, h);
    this.camera.updateProjectionMatrix();
    this.renderer.setSize(w, h, false);
    this.renderer.domElement.style.width = '100%';
    this.renderer.domElement.style.height = '100%';
  }

  setGeometry(geom, resetCamera) {
    if (!geom || !geom.dimensions) {
      return;
    }
    this.geometry = geom;
    if (!this.webglReady) {
      return;
    }
    while (this.shedRoot.children.length > 0) {
      const child = this.shedRoot.children.pop();
      this.disposeObject(child);
    }
    this.shellMaterials = [];
    this.doorPivots = [];
    this.buildShed(geom);
    this.applyToggleStates(true);
    if (resetCamera) {
      this.applyPreset('frontCorner', true);
    }
  }

  disposeObject(obj) {
    obj.traverse((node) => {
      if (node.geometry) {
        node.geometry.dispose();
      }
      if (node.material) {
        const mats = Array.isArray(node.material) ? node.material : [node.material];
        mats.forEach((m) => {
          if (m.map) {
            m.map.dispose();
          }
          m.dispose();
        });
      }
    });
  }

  buildShed(geom) {
    const d = geom.dimensions;
    const r = geom.roof;
    const b = geom.base;
    const f = geom.framing;
    const a = geom.appearance;

    const frontLen = d.frontOnLengthWall ? d.lengthMeters : d.widthMeters;
    const sideLen = d.frontOnLengthWall ? d.widthMeters : d.lengthMeters;
    const studThick = Math.max(0.038, f.studThicknessMm / 1000.0);
    const studDepth = Math.max(0.065, f.studDepthMm / 1000.0);
    const floorDepth = Math.max(0.09, f.floorJoistDepthMm / 1000.0);
    const rafterDepth = Math.max(0.07, f.rafterDepthMm / 1000.0);
    const spacingM = Math.max(0.3, f.studSpacingMm / 1000.0);

    const timberMat = new THREE.MeshStandardMaterial({ color: '#c89b63', roughness: 0.85 });
    const bearerMat = new THREE.MeshStandardMaterial({ color: '#7a5230', roughness: 0.9 });
    const basePadMat = new THREE.MeshStandardMaterial({ color: '#a0aec0', roughness: 0.95 });
    const quickJackMat = new THREE.MeshStandardMaterial({ color: '#2c4c3b', roughness: 0.5, metalness: 0.3 });
    const steelMat = new THREE.MeshStandardMaterial({ color: '#4a6b8a', roughness: 0.4, metalness: 0.6 });
    const floorDeckMat = new THREE.MeshStandardMaterial({ color: '#d7be95', roughness: 0.88 });
    const isMetal = (a.cladding || '').toLowerCase().includes('metal');
    const isVerticalCladding = (a.claddingOrientation || '').toLowerCase() === 'vertical';
    const claddingTex = makeWoodTexture(a.claddingHex || '#d6ab7c', isMetal || isVerticalCladding);
    const claddingMat = new THREE.MeshStandardMaterial({
      map: claddingTex,
      roughness: isMetal ? 0.45 : 0.8,
      metalness: isMetal ? 0.35 : 0.04,
      transparent: true,
      opacity: 1.0,
      side: THREE.DoubleSide,
    });
    this.shellMaterials.push(claddingMat);

    const liningHex =
      f.internalLining && f.internalLining !== 'None'
        ? '#e8d5b7'
        : f.insulated
          ? '#d6dee2'
          : '#ceb184';
    const liningMat = new THREE.MeshStandardMaterial({
      color: liningHex,
      roughness: f.insulated && (!f.internalLining || f.internalLining === 'None') ? 0.35 : 0.88,
      metalness: f.insulated && (!f.internalLining || f.internalLining === 'None') ? 0.5 : 0.0,
      transparent: true,
      opacity: 1.0,
      side: THREE.DoubleSide,
    });
    this.shellMaterials.push(liningMat);

    const isPolycarbonate = (a.roofingMaterial || '').toLowerCase().includes('polycarbonate');
    const roofMat = new THREE.MeshStandardMaterial({
      color: a.roofHex || '#3f4a56',
      roughness: isPolycarbonate ? 0.25 : 0.72,
      metalness: (a.roofingMaterial || '').toLowerCase().includes('metal') ? 0.45 : 0.05,
      transparent: isPolycarbonate,
      opacity: isPolycarbonate ? 0.72 : 1.0,
    });
    const trimMat = new THREE.MeshStandardMaterial({
      color: a.trimHex || '#8d5b34',
      roughness: 0.78,
    });
    const upvcMat = new THREE.MeshStandardMaterial({
      color: '#f4f6f8',
      roughness: 0.35,
      metalness: 0.05,
    });
    const glassMat = new THREE.MeshStandardMaterial({
      color: '#bfe3f7',
      roughness: 0.15,
      metalness: 0.1,
      transparent: true,
      opacity: 0.65,
      side: THREE.DoubleSide,
    });

    // Base height
    const baseHeight = b.solidBase ? 0.10 : 0.16;
    const baseGroup = new THREE.Group();
    if (b.solidBase) {
      addBox(baseGroup, frontLen + 0.16, baseHeight, sideLen + 0.16, 0, baseHeight / 2, 0, basePadMat);
    } else {
      const rows = Math.max(2, b.bearerRows || 2);
      const cols = Math.max(2, b.supportsPerBearer || 2);
      for (let i = 0; i < rows; i++) {
        const z = -sideLen / 2 + 0.15 + (i * (sideLen - 0.3)) / Math.max(1, rows - 1);
        if (!b.quickJack) {
          addBox(baseGroup, frontLen, 0.09, 0.09, 0, baseHeight - 0.045, z, bearerMat);
        }
        for (let j = 0; j < cols; j++) {
          const x = -frontLen / 2 + 0.15 + (j * (frontLen - 0.3)) / Math.max(1, cols - 1);
          if (b.quickJack) {
            const plate = new THREE.Mesh(
              new THREE.CylinderGeometry(0.11, 0.13, 0.03, 12),
              quickJackMat
            );
            plate.position.set(x, 0.015, z);
            baseGroup.add(plate);
            addBox(baseGroup, 0.05, baseHeight, 0.05, x, baseHeight / 2, z, quickJackMat);
          } else if (b.groundScrews) {
            const screw = new THREE.Mesh(
              new THREE.CylinderGeometry(0.04, 0.04, baseHeight, 10),
              steelMat
            );
            screw.position.set(x, baseHeight / 2, z);
            baseGroup.add(screw);
          } else {
            addBox(baseGroup, 0.16, 0.08, 0.16, x, 0.04, z, basePadMat);
          }
        }
      }
    }
    this.shedRoot.add(baseGroup);

    // Floor framing + deck
    const floorY = baseHeight;
    const framingGroup = new THREE.Group();
    const deckTopY = floorY + floorDepth + 0.02;
    addBox(framingGroup, frontLen, floorDepth, studThick, 0, floorY + floorDepth / 2, sideLen / 2 - studThick / 2, timberMat);
    addBox(framingGroup, frontLen, floorDepth, studThick, 0, floorY + floorDepth / 2, -sideLen / 2 + studThick / 2, timberMat);
    const joistCount = Math.max(2, Math.ceil(frontLen / spacingM) + 1);
    for (let i = 0; i < joistCount; i++) {
      const x = -frontLen / 2 + studThick / 2 + (i * (frontLen - studThick)) / (joistCount - 1);
      addBox(framingGroup, studThick, floorDepth, sideLen - studThick * 2, x, floorY + floorDepth / 2, 0, timberMat);
    }
    this.shedRoot.add(framingGroup);

    const floorDeck = addBox(this.shedRoot, frontLen, 0.02, sideLen, 0, floorY + floorDepth + 0.01, 0, floorDeckMat);
    this.shellMaterials.push(floorDeckMat);
    floorDeckMat.transparent = true;
    floorDeck.receiveShadow = true;

    // Walls (framing + shell cutouts + openings)
    const profiles = computeWallProfiles(geom);
    const openings = geom.openings || [];
    Object.keys(profiles).forEach((face) => {
      const prof = profiles[face];
      const wallOpenings = openings.filter((op) => op.wall === face);
      const wg = createWallGroupTransform(face, frontLen, sideLen);
      wg.position.y = deckTopY;
      this.buildWall(
        wg,
        prof,
        wallOpenings,
        studThick,
        studDepth,
        spacingM,
        timberMat,
        claddingMat,
        liningMat,
        trimMat,
        upvcMat,
        glassMat
      );
      this.shedRoot.add(wg);
    });

    // Gable infill triangles for pitched roofs
    if (!r.monoPitch) {
      this.buildGableInfills(frontLen, sideLen, deckTopY + d.eavesHeightMeters, r.riseMeters, r.gambrel, d.frontOnLengthWall, claddingMat, timberMat, studThick);
    }

    // Roof assembly (liftable!)
    this.roofGroup = new THREE.Group();
    this.buildRoof(
      this.roofGroup,
      frontLen,
      sideLen,
      deckTopY + d.eavesHeightMeters,
      r,
      d.frontOnLengthWall,
      profiles,
      rafterDepth,
      spacingM,
      roofMat,
      timberMat,
      trimMat
    );
    this.shedRoot.add(this.roofGroup);

    // Subtle 1.75m human scale silhouette
    this.scaleFigure = this.buildHumanSilhouette();
    this.scaleFigure.position.set(frontLen / 2 + 0.82, 0, sideLen / 2 + 0.35);
    this.shedRoot.add(this.scaleFigure);
  }

  buildWall(wg, prof, openings, studThick, studDepth, spacingM, timberMat, claddingMat, liningMat, trimMat, upvcMat, glassMat) {
    const len = prof.len;
    const hL = prof.leftH;
    const hR = prof.rightH;

    // Cladding shape with true rectangular cutouts
    const shape = new THREE.Shape();
    shape.moveTo(0, 0);
    shape.lineTo(len, 0);
    shape.lineTo(len, hR);
    shape.lineTo(0, hL);
    shape.closePath();

    openings.forEach((op) => {
      const ox = op.offsetFromLeftMm / 1000.0;
      const ow = op.widthMm / 1000.0;
      const oh = op.heightMm / 1000.0;
      const oy = op.sillHeightMm / 1000.0;
      if (ox >= 0.02 && ox + ow <= len - 0.02 && oy + oh <= Math.min(hL, hR) + 0.05) {
        const hole = new THREE.Path();
        hole.moveTo(ox, oy);
        hole.lineTo(ox + ow, oy);
        hole.lineTo(ox + ow, oy + oh);
        hole.lineTo(ox, oy + oh);
        hole.closePath();
        shape.holes.push(hole);
      }
    });

    const outerGeo = new THREE.ExtrudeGeometry(shape, { depth: WALL_SHELL_THICKNESS, bevelEnabled: false });
    const outerMesh = new THREE.Mesh(outerGeo, claddingMat);
    outerMesh.position.z = -WALL_SHELL_THICKNESS;
    outerMesh.castShadow = true;
    outerMesh.receiveShadow = true;
    wg.add(outerMesh);

    const innerGeo = new THREE.ExtrudeGeometry(shape, { depth: WALL_LINING_THICKNESS, bevelEnabled: false });
    const innerMesh = new THREE.Mesh(innerGeo, liningMat);
    innerMesh.position.z = -studDepth - WALL_LINING_THICKNESS;
    wg.add(innerMesh);

    // Timber framing studs & plates inside cavity
    const frameZ = -studDepth / 2 - WALL_SHELL_THICKNESS * 0.5;
    addBox(wg, len, studThick, studDepth, len / 2, studThick / 2, frameZ, timberMat);
    addBeamBetween(
      wg,
      new THREE.Vector3(0, hL - studThick / 2, frameZ),
      new THREE.Vector3(len, hR - studThick / 2, frameZ),
      studThick,
      studDepth,
      timberMat
    );

    const studCount = Math.max(2, Math.ceil(len / spacingM) + 1);
    for (let i = 0; i < studCount; i++) {
      const x = studThick / 2 + (i * (len - studThick)) / (studCount - 1);
      const topY = wallFrameHeightAt(hL, hR, len, x) - studThick;
      const hit = openings.find((op) => {
        const ox = op.offsetFromLeftMm / 1000.0;
        const ow = op.widthMm / 1000.0;
        return x > ox + 0.02 && x < ox + ow - 0.02;
      });
      if (hit) {
        const oy = hit.sillHeightMm / 1000.0;
        const oh = hit.heightMm / 1000.0;
        if (oy > studThick + 0.04) {
          addBox(wg, studThick, oy - studThick, studDepth, x, studThick + (oy - studThick) / 2, frameZ, timberMat);
        }
        if (topY - (oy + oh) > 0.05) {
          const ch = topY - (oy + oh);
          addBox(wg, studThick, ch, studDepth, x, oy + oh + ch / 2, frameZ, timberMat);
        }
      } else {
        addBox(wg, studThick, topY - studThick, studDepth, x, studThick + (topY - studThick) / 2, frameZ, timberMat);
      }
    }

    // Opening trims, doors, and windows
    openings.forEach((op) => {
      const ox = op.offsetFromLeftMm / 1000.0;
      const ow = op.widthMm / 1000.0;
      const oh = op.heightMm / 1000.0;
      const oy = op.sillHeightMm / 1000.0;

      // King studs & header
      addBox(wg, studThick, oh, studDepth, ox - studThick / 2, oy + oh / 2, frameZ, timberMat);
      addBox(wg, studThick, oh, studDepth, ox + ow + studThick / 2, oy + oh / 2, frameZ, timberMat);
      addBox(wg, ow + studThick * 2, studThick * 1.6, studDepth, ox + ow / 2, oy + oh + studThick * 0.8, frameZ, timberMat);

      if (op.kind === 'DOOR') {
        this.buildDoor(wg, ox, ow, oh, op.style || 'Single Door', trimMat, upvcMat, glassMat);
      } else {
        addBox(wg, ow, studThick, studDepth, ox + ow / 2, oy - studThick / 2, frameZ, timberMat);
        this.buildWindow(wg, ox, oy, ow, oh, op.style || 'Fixed', trimMat, upvcMat, glassMat);
      }
    });
  }

  buildDoor(wg, ox, ow, oh, style, trimMat, upvcMat, glassMat) {
    const lower = style.toLowerCase();
    const isUpvc = lower.includes('upvc') || lower.includes('pvc');
    const isFrench = lower.includes('french');
    const isBifold = lower.includes('bi-fold') || lower.includes('bifold');
    const frameMat = isUpvc ? upvcMat : trimMat;
    const doorDepth = 0.04;
    const zFront = 0.01;
    const hardwareMat = new THREE.MeshStandardMaterial({ color: '#2d3748', metalness: 0.7, roughness: 0.3 });

    // Frame architrave
    addBox(wg, 0.05, oh + 0.04, 0.03, ox - 0.015, oh / 2, 0.005, frameMat);
    addBox(wg, 0.05, oh + 0.04, 0.03, ox + ow + 0.015, oh / 2, 0.005, frameMat);
    addBox(wg, ow + 0.1, 0.05, 0.03, ox + ow / 2, oh + 0.015, 0.005, frameMat);

    if (isBifold) {
      const panels = ow >= 2.7 ? 4 : 3;
      const leafW = ow / panels - 0.006;
      for (let i = 0; i < panels; i++) {
        const pivot = new THREE.Group();
        const isRightEdge = i === panels - 1;
        pivot.position.set(isRightEdge ? ox + ow : ox + i * (ow / panels), 0, zFront);
        const dir = isRightEdge ? -1 : 1;
        addBox(pivot, leafW, oh - 0.02, doorDepth, dir * (leafW / 2), oh / 2, -doorDepth / 2, frameMat);
        addBox(pivot, Math.max(0.15, leafW - 0.14), oh - 0.24, 0.014, dir * (leafW / 2), oh / 2 + 0.02, -doorDepth / 2, glassMat);
        wg.add(pivot);
        this.doorPivots.push({ pivot, openAngle: isRightEdge ? Math.PI * 0.44 : -Math.PI * 0.44 });
      }
      return;
    }

    if (lower.includes('double') || isFrench) {
      const leafW = ow / 2 - 0.008;
      const leftPivot = new THREE.Group();
      leftPivot.position.set(ox, 0, zFront);
      addBox(leftPivot, leafW, oh - 0.01, doorDepth, leafW / 2, oh / 2, -doorDepth / 2, frameMat);
      if (isFrench) {
        addBox(leftPivot, Math.max(0.18, leafW - 0.16), oh - 0.28, 0.014, leafW / 2, oh / 2 + 0.04, -doorDepth / 2, glassMat);
      }
      addBox(leftPivot, 0.03, 0.12, 0.03, leafW - 0.06, oh * 0.48, 0.015, hardwareMat);
      wg.add(leftPivot);
      this.doorPivots.push({ pivot: leftPivot, openAngle: -Math.PI * 0.44 });

      const rightPivot = new THREE.Group();
      rightPivot.position.set(ox + ow, 0, zFront);
      addBox(rightPivot, leafW, oh - 0.01, doorDepth, -leafW / 2, oh / 2, -doorDepth / 2, frameMat);
      if (isFrench) {
        addBox(rightPivot, Math.max(0.18, leafW - 0.16), oh - 0.28, 0.014, -leafW / 2, oh / 2 + 0.04, -doorDepth / 2, glassMat);
      }
      addBox(rightPivot, 0.03, 0.12, 0.03, -leafW + 0.06, oh * 0.48, 0.015, hardwareMat);
      wg.add(rightPivot);
      this.doorPivots.push({ pivot: rightPivot, openAngle: Math.PI * 0.44 });
    } else if (lower.includes('stable')) {
      const halfH = oh / 2 - 0.01;
      const upperPivot = new THREE.Group();
      upperPivot.position.set(ox, oh / 2, zFront);
      addBox(upperPivot, ow - 0.01, halfH, doorDepth, ow / 2, halfH / 2, -doorDepth / 2, trimMat);
      addBox(upperPivot, 0.03, 0.10, 0.03, ow - 0.07, halfH * 0.35, 0.015, hardwareMat);
      wg.add(upperPivot);
      this.doorPivots.push({ pivot: upperPivot, openAngle: -Math.PI * 0.48 });

      const lowerPivot = new THREE.Group();
      lowerPivot.position.set(ox, 0, zFront);
      addBox(lowerPivot, ow - 0.01, halfH, doorDepth, ow / 2, halfH / 2, -doorDepth / 2, trimMat);
      addBox(lowerPivot, 0.03, 0.10, 0.03, ow - 0.07, halfH * 0.72, 0.015, hardwareMat);
      wg.add(lowerPivot);
      this.doorPivots.push({ pivot: lowerPivot, openAngle: -Math.PI * 0.16 });
    } else {
      const pivot = new THREE.Group();
      pivot.position.set(ox, 0, zFront);
      addBox(pivot, ow - 0.01, oh - 0.01, doorDepth, ow / 2, oh / 2, -doorDepth / 2, frameMat);
      if (isUpvc) {
        addBox(pivot, Math.max(0.24, ow - 0.22), oh * 0.48, 0.014, ow / 2, oh * 0.66, -doorDepth / 2, glassMat);
      }
      addBox(pivot, 0.03, 0.12, 0.03, ow - 0.07, oh * 0.48, 0.015, hardwareMat);
      wg.add(pivot);
      this.doorPivots.push({ pivot, openAngle: -Math.PI * 0.44 });
    }
  }

  buildWindow(wg, ox, oy, ow, oh, style, trimMat, upvcMat, glassMat) {
    const lower = style.toLowerCase();
    const isUpvc = lower.includes('upvc') || lower.includes('pvc');
    const frameMat = isUpvc ? upvcMat : trimMat;
    // Outer frame + drip sill
    addBox(wg, ow + 0.08, 0.04, 0.09, ox + ow / 2, oy - 0.015, 0.015, frameMat);
    addBox(wg, ow + 0.06, 0.035, 0.05, ox + ow / 2, oy + oh + 0.01, 0.005, frameMat);
    addBox(wg, 0.035, oh, 0.05, ox + 0.01, oy + oh / 2, 0.005, frameMat);
    addBox(wg, 0.035, oh, 0.05, ox + ow - 0.01, oy + oh / 2, 0.005, frameMat);

    // Glazing pane
    addBox(wg, ow - 0.04, oh - 0.04, 0.012, ox + ow / 2, oy + oh / 2, -0.01, glassMat);
    if (!lower.includes('styrene')) {
      addBox(wg, 0.024, oh - 0.04, 0.028, ox + ow / 2, oy + oh / 2, 0.0, frameMat);
      addBox(wg, ow - 0.04, 0.024, 0.028, ox + ow / 2, oy + oh / 2, 0.0, frameMat);
    }
    if (lower.includes('opening')) {
      const latchMat = new THREE.MeshStandardMaterial({ color: '#1a202c', metalness: 0.8, roughness: 0.25 });
      addBox(wg, 0.04, 0.018, 0.025, ox + ow / 2 + 0.08, oy + 0.06, 0.012, latchMat);
    }
  }

  buildGableInfills(frontLen, sideLen, eavesY, rise, gambrel, frontOnLength, claddingMat, timberMat, studThick) {
    const span = frontOnLength ? sideLen : frontLen;
    const run = frontOnLength ? frontLen : sideLen;
    const shape = new THREE.Shape();
    shape.moveTo(-span / 2, 0);
    if (gambrel) {
      const lowerRun = (span / 2) * 0.25;
      const lowerRise = rise * 0.62;
      shape.lineTo(-span / 2 + lowerRun, lowerRise);
      shape.lineTo(0, rise);
      shape.lineTo(span / 2 - lowerRun, lowerRise);
    } else {
      shape.lineTo(0, rise);
    }
    shape.lineTo(span / 2, 0);
    shape.closePath();

    [-run / 2, run / 2 - WALL_SHELL_THICKNESS].forEach((offset) => {
      const geo = new THREE.ExtrudeGeometry(shape, { depth: WALL_SHELL_THICKNESS, bevelEnabled: false });
      const mesh = new THREE.Mesh(geo, claddingMat);
      mesh.position.y = eavesY;
      if (frontOnLength) {
        mesh.rotation.y = Math.PI / 2;
        mesh.position.x = offset;
      } else {
        mesh.position.z = offset;
      }
      this.shedRoot.add(mesh);
      // Tie beam
      if (frontOnLength) {
        addBox(this.shedRoot, studThick, studThick * 1.4, span, offset, eavesY + studThick, 0, timberMat);
      } else {
        addBox(this.shedRoot, span, studThick * 1.4, studThick, 0, eavesY + studThick, offset, timberMat);
      }
    });
  }

  buildRoof(group, frontLen, sideLen, eavesY, r, frontOnLength, profiles, rafterDepth, spacingM, roofMat, timberMat, trimMat) {
    const over = r.overhangMeters || 0.3;
    const rise = r.riseMeters;
    const w = frontLen;
    const l = sideLen;

    if (r.monoPitch) {
      const slopeAlongZ = frontOnLength ? !r.slopeAlongLength : r.slopeAlongLength;
      const slopeSpan = slopeAlongZ ? l : w;
      const runLen = slopeAlongZ ? w : l;
      const isLean = (r.roofType || '').toLowerCase().includes('lean');
      const placement = computeMonoPitchRoofPlacement(profiles, slopeAlongZ, rise, slopeSpan, over, isLean);
      const { tilt, slopeLen, shiftX, shiftZ, shiftY } = placement;
      const panelW = slopeAlongZ ? runLen + over * 2 : slopeLen;
      const panelL = slopeAlongZ ? slopeLen : runLen + over * 2;
      const rafterCenterY = eavesY + rise / 2 + rafterDepth * 0.25 + shiftY;
      const deckCenterY = rafterCenterY + (rafterDepth / 2 + 0.0225) / Math.cos(tilt.angle);
      const deck = addBox(group, panelW, 0.045, panelL, shiftX, deckCenterY, shiftZ, roofMat);
      deck.rotation[tilt.axis] = tilt.rotation;
      const rafterLen = isLean ? slopeLen : slopeLen - 0.06;
      const rafters = Math.max(2, Math.ceil(runLen / spacingM) + 1);
      for (let i = 0; i < rafters; i++) {
        const pos = -runLen / 2 + (i * runLen) / (rafters - 1);
        const rf = slopeAlongZ
          ? addBox(group, 0.045, rafterDepth, rafterLen, pos, rafterCenterY, shiftZ, timberMat)
          : addBox(group, rafterLen, rafterDepth, 0.045, shiftX, rafterCenterY, pos, timberMat);
        rf.rotation[tilt.axis] = tilt.rotation;
      }
      return;
    }

    const span = frontOnLength ? l : w;
    const runLen = frontOnLength ? w : l;
    const totalRun = runLen + over * 2;
    const halfSpan = span / 2;

    if (r.gambrel) {
      const lowerRun = halfSpan * 0.25;
      const lowerRise = rise * 0.62;
      const pts = [
        [-halfSpan - over * 0.5, -over * 0.5],
        [-halfSpan + lowerRun, lowerRise],
        [0, rise],
        [halfSpan - lowerRun, lowerRise],
        [halfSpan + over * 0.5, -over * 0.5],
      ];
      for (let s = 0; s < pts.length - 1; s++) {
        const [x1, y1] = pts[s];
        const [x2, y2] = pts[s + 1];
        const segLen = Math.hypot(x2 - x1, y2 - y1);
        const ang = Math.atan2(y2 - y1, x2 - x1);
        const mx = (x1 + x2) / 2;
        const my = eavesY + (y1 + y2) / 2 + 0.03;
        const panel = frontOnLength
          ? addBox(group, totalRun, 0.045, segLen, 0, my, mx, roofMat)
          : addBox(group, segLen, 0.045, totalRun, mx, my, 0, roofMat);
        if (frontOnLength) {
          panel.rotation.x = -ang;
        } else {
          panel.rotation.z = ang;
        }
      }
      return;
    }

    // Standard Apex dual-pitch roof
    const angle = Math.atan2(rise, halfSpan);
    const slopeLen = Math.hypot(halfSpan, rise) + over;
    const midOff = (halfSpan + over * 0.35) / 2;
    const midY = eavesY + rise / 2 + 0.025;
    [-1, 1].forEach((side) => {
      const panel = frontOnLength
        ? addBox(group, totalRun, 0.045, slopeLen, 0, midY, side * midOff, roofMat)
        : addBox(group, slopeLen, 0.045, totalRun, side * midOff, midY, 0, roofMat);
      if (frontOnLength) {
        panel.rotation.x = side * angle;
      } else {
        panel.rotation.z = -side * angle;
      }
    });
    // Ridge board + fascia strips
    if (frontOnLength) {
      addBox(group, totalRun, rafterDepth, 0.045, 0, eavesY + rise - 0.02, 0, timberMat);
    } else {
      addBox(group, 0.045, rafterDepth, totalRun, 0, eavesY + rise - 0.02, 0, timberMat);
    }
    const pairs = Math.max(2, Math.ceil(runLen / spacingM) + 1);
    for (let i = 0; i < pairs; i++) {
      const rPos = -runLen / 2 + (i * runLen) / (pairs - 1);
      [-1, 1].forEach((side) => {
        const p1 = frontOnLength
          ? new THREE.Vector3(rPos, eavesY, side * halfSpan)
          : new THREE.Vector3(side * halfSpan, eavesY, rPos);
        const p2 = frontOnLength
          ? new THREE.Vector3(rPos, eavesY + rise, 0)
          : new THREE.Vector3(0, eavesY + rise, rPos);
        addBeamBetween(group, p1, p2, 0.042, rafterDepth * 0.85, timberMat);
      });
    }
    // Bargeboard accents
    [-totalRun / 2, totalRun / 2].forEach((edge) => {
      const pt = frontOnLength ? new THREE.Vector3(edge, eavesY + rise + 0.03, 0) : new THREE.Vector3(0, eavesY + rise + 0.03, edge);
      [-1, 1].forEach((side) => {
        const eave = frontOnLength
          ? new THREE.Vector3(edge, eavesY - 0.05, side * (halfSpan + over * 0.8))
          : new THREE.Vector3(side * (halfSpan + over * 0.8), eavesY - 0.05, edge);
        addBeamBetween(group, eave, pt, 0.03, 0.11, trimMat);
      });
    });

    if (r.includeRoofTrim) {
      [-1, 1].forEach((side) => {
        const eaveOff = side * (halfSpan + over * 0.72);
        if (frontOnLength) {
          addBox(group, totalRun, 0.12, 0.03, 0, eavesY - 0.06, eaveOff, trimMat);
        } else {
          addBox(group, 0.03, 0.12, totalRun, eaveOff, eavesY - 0.06, 0, trimMat);
        }
      });
    }
    if (r.includeGuttering) {
      const gutterMat = new THREE.MeshStandardMaterial({ color: '#2d3748', roughness: 0.4, metalness: 0.2 });
      [-1, 1].forEach((side) => {
        const gOff = side * (halfSpan + over * 0.82);
        if (frontOnLength) {
          addBox(group, totalRun, 0.07, 0.08, 0, eavesY - 0.12, gOff, gutterMat);
          addBox(group, 0.055, eavesY, 0.055, totalRun / 2 - 0.08, eavesY / 2 - 0.06, gOff, gutterMat);
        } else {
          addBox(group, 0.08, 0.07, totalRun, gOff, eavesY - 0.12, 0, gutterMat);
          addBox(group, 0.055, eavesY, 0.055, gOff, eavesY / 2 - 0.06, totalRun / 2 - 0.08, gutterMat);
        }
      });
    }
  }

  buildHumanSilhouette() {
    const g = new THREE.Group();
    const mat = new THREE.MeshStandardMaterial({
      color: '#52606d',
      roughness: 0.7,
      transparent: true,
      opacity: 0.55,
    });
    // Legs (0.86m)
    const legGeo = new THREE.CylinderGeometry(0.065, 0.055, 0.86, 10);
    const lLeg = new THREE.Mesh(legGeo, mat);
    lLeg.position.set(-0.08, 0.43, 0);
    const rLeg = new THREE.Mesh(legGeo, mat);
    rLeg.position.set(0.08, 0.43, 0);
    g.add(lLeg, rLeg);
    // Torso (0.62m -> 1.48m)
    const torso = new THREE.Mesh(new THREE.CylinderGeometry(0.16, 0.12, 0.62, 12), mat);
    torso.position.set(0, 1.17, 0);
    g.add(torso);
    // Head (radius 0.115m -> top at ~1.75m)
    const head = new THREE.Mesh(new THREE.SphereGeometry(0.115, 14, 12), mat);
    head.position.set(0, HUMAN_HEIGHT_M - 0.115, 0);
    g.add(head);
    return g;
  }

  applyToggleStates(immediate) {
    this.shellMaterials.forEach((mat) => {
      mat.opacity = this.xray ? 0.15 : 1.0;
      mat.depthWrite = !this.xray;
      mat.needsUpdate = true;
    });
    if (this.scaleFigure) {
      this.scaleFigure.visible = this.showScale;
    }
    if (immediate && this.roofGroup) {
      this.roofLiftCurrent = this.liftRoof ? ROOF_LIFT_M : 0;
      this.roofGroup.position.y = this.roofLiftCurrent;
    }
    this.root.querySelectorAll('[data-toggle]').forEach((btn) => {
      const key = btn.getAttribute('data-toggle');
      const active =
        (key === 'xray' && this.xray) ||
        (key === 'liftRoof' && this.liftRoof) ||
        (key === 'openDoor' && this.openDoor) ||
        (key === 'scale' && this.showScale);
      btn.classList.toggle('is-active', active);
      btn.setAttribute('aria-pressed', active ? 'true' : 'false');
    });
  }

  applyPreset(preset, immediate) {
    const d = this.geometry ? this.geometry.dimensions : { widthMeters: 2.4, lengthMeters: 3.0, ridgeHeightMeters: 2.7 };
    const span = Math.max(d.widthMeters, d.lengthMeters, d.ridgeHeightMeters);
    const dist = Math.max(4.6, span * 2.05);
    this.goalTarget.set(0, d.ridgeHeightMeters * 0.46, 0);
    if (preset === 'frontCorner') {
      this.goalTheta = 0.72;
      this.goalPhi = 1.16;
      this.goalRadius = dist;
    } else if (preset === 'backCorner') {
      this.goalTheta = -2.42;
      this.goalPhi = 1.16;
      this.goalRadius = dist;
    } else if (preset === 'front') {
      this.goalTheta = 0.0;
      this.goalPhi = 1.38;
      this.goalRadius = dist * 0.96;
    } else if (preset === 'side') {
      this.goalTheta = Math.PI / 2;
      this.goalPhi = 1.38;
      this.goalRadius = dist * 0.96;
    } else if (preset === 'top') {
      this.goalTheta = 0.0;
      this.goalPhi = 0.16;
      this.goalRadius = dist * 1.15;
    }
    if (immediate) {
      this.theta = this.goalTheta;
      this.phi = this.goalPhi;
      this.radius = this.goalRadius;
      this.target.copy(this.goalTarget);
    }
  }

  switchTab(tab) {
    const active = tab || '3d';
    this.root.querySelectorAll('[data-view-tab]').forEach((btn) => {
      const match = btn.getAttribute('data-view-tab') === active;
      btn.classList.toggle('preview-tab-active', match);
      btn.setAttribute('aria-selected', match ? 'true' : 'false');
    });
    this.root.querySelectorAll('[data-view-pane]').forEach((pane) => {
      pane.hidden = pane.getAttribute('data-view-pane') !== active;
    });
    if (active === '3d') {
      this.handleResize();
    }
  }

  animate() {
    if (this.disposed) {
      return;
    }
    requestAnimationFrame(() => this.animate());
    // Smooth camera damping
    this.theta += (this.goalTheta - this.theta) * 0.16;
    this.phi += (this.goalPhi - this.phi) * 0.16;
    this.radius += (this.goalRadius - this.radius) * 0.16;
    this.target.lerp(this.goalTarget, 0.16);

    const sinPhi = Math.sin(this.phi);
    this.camera.position.set(
      this.target.x + this.radius * sinPhi * Math.sin(this.theta),
      this.target.y + this.radius * Math.cos(this.phi),
      this.target.z + this.radius * sinPhi * Math.cos(this.theta)
    );
    this.camera.lookAt(this.target);

    // Smooth roof lift & door swing
    if (this.roofGroup) {
      const goalY = this.liftRoof ? ROOF_LIFT_M : 0;
      this.roofLiftCurrent += (goalY - this.roofLiftCurrent) * 0.14;
      this.roofGroup.position.y = this.roofLiftCurrent;
    }
    const goalDoor = this.openDoor ? 1 : 0;
    this.doorProgress += (goalDoor - this.doorProgress) * 0.14;
    this.doorPivots.forEach((d) => {
      d.pivot.rotation.y = d.openAngle * this.doorProgress;
    });

    this.renderer.render(this.scene, this.camera);
  }
}

function parseJsonPayload(el) {
  if (!el) {
    return null;
  }
  const raw = el.textContent || el.getAttribute('data-geometry') || '';
  if (!raw.trim()) {
    return null;
  }
  try {
    return JSON.parse(raw);
  } catch (e) {
    return null;
  }
}

function sync2dImages(root) {
  const payloadEl = document.getElementById(root.getAttribute('data-sync-source') || '');
  if (!payloadEl) {
    return;
  }
  ['front', 'side', 'floor'].forEach((key) => {
    const uri = payloadEl.getAttribute('data-' + key + '-uri') || '';
    const img = root.querySelector('[data-svg-img="' + key + '"]');
    if (img && uri) {
      img.setAttribute('src', uri);
    }
  });
}

function initAll() {
  document.querySelectorAll('[data-shed-3d-root]').forEach((root) => {
    const id = root.id || Math.random().toString(36).slice(2);
    let viewer = INSTANCES.get(id);
    if (!viewer) {
      viewer = new ShedViewer(root);
      INSTANCES.set(id, viewer);
    }
    const syncId = root.getAttribute('data-sync-source');
    const jsonEl = syncId
      ? document.getElementById(syncId)
      : root.querySelector('[data-role="geometry-json"]');
    const geom = parseJsonPayload(jsonEl);
    viewer.setGeometry(geom, true);
    if (syncId) {
      sync2dImages(root);
    }
    viewer.switchTab(viewer.webglReady ? '3d' : 'front');
  });
}

function syncFromDom() {
  INSTANCES.forEach((viewer, id) => {
    const root = document.getElementById(id);
    if (!root) {
      return;
    }
    const syncId = root.getAttribute('data-sync-source');
    const jsonEl = syncId
      ? document.getElementById(syncId)
      : root.querySelector('[data-role="geometry-json"]');
    const geom = parseJsonPayload(jsonEl);
    if (geom) {
      viewer.setGeometry(geom, false);
    }
    if (syncId) {
      sync2dImages(root);
    }
  });
}

window.Shed3dViewer = {
  initAll,
  syncFromDom,
  switchViewTab(rootId, tab) {
    const viewer = INSTANCES.get(rootId);
    if (viewer) {
      viewer.switchTab(tab);
    }
  },
  setPreset(rootId, preset) {
    const viewer = INSTANCES.get(rootId);
    if (viewer) {
      viewer.applyPreset(preset, false);
    }
  },
  toggleOption(rootId, option) {
    const viewer = INSTANCES.get(rootId);
    if (!viewer) {
      return;
    }
    if (option === 'xray') {
      viewer.xray = !viewer.xray;
    } else if (option === 'liftRoof') {
      viewer.liftRoof = !viewer.liftRoof;
    } else if (option === 'openDoor') {
      viewer.openDoor = !viewer.openDoor;
    } else if (option === 'scale') {
      viewer.showScale = !viewer.showScale;
    }
    viewer.applyToggleStates(false);
  },
};

if (document.readyState === 'loading') {
  document.addEventListener('DOMContentLoaded', initAll);
} else {
  initAll();
}
