import * as THREE from 'three';
import { GLTFLoader } from '../jsm/loaders/GLTFLoader.js';
import { MeshoptDecoder } from '../jsm/libs/meshopt_decoder.module.js';
import { MOTIONS } from './motions.js';

export const SLOTS = ['shirt', 'bra', 'skirt', 'pants', 'panties'];

const HINTS = {
  hips: ['hips', 'pelvis'],
  spine: ['spine1', 'spine'],
  chest: ['spine2', 'chest'],
  neck: ['neck'],
  head: ['head', 'skull'],
  lShoulder: ['leftshoulder'],
  rShoulder: ['rightshoulder'],
  lArm: ['leftarm'],
  rArm: ['rightarm'],
  lForeArm: ['leftforearm'],
  rForeArm: ['rightforearm'],
  lThigh: ['leftupleg', 'leftthigh', 'leftleg'],
  rThigh: ['rightupleg', 'rightthigh', 'rightleg'],
  lFoot: ['leftfoot', 'lefttoe'],
  rFoot: ['rightfoot', 'righttoe']
};

const norm = (s) => (s || '').toLowerCase().replace(/[^a-z]/g, '');

const LOOK_DEFAULT = {
  skin: '#f0c4ab',
  hair: '#3a2a25',
  top: '#b9c8f0',
  bottom: '#3d4a6b',
  eye: '#4a3a2a'
};

export class Body {
  constructor(scene) {
    this.scene = scene;
    this.root = new THREE.Group();
    this.scene.add(this.root);

    this.bones = {};
    this.boneList = [];
    this.garments = {};
    this.details = {};
    this.hasSeparateClothes = false;
    this.model = null;
    this.ready = false;
    this.mouthMesh = null;
    this.mouthIndex = -1;

    this.t = 0;
    this.blink = 0;
    this.blinkTimer = 2.4;
    this.speaking = false;
    this.mouthOpen = 0;
    this.lastMouth = 0;

    this.lookUpTarget = 0;
    this.lookUpAmount = 0;
    this.step = 0;
    this.stepTarget = 0;
    this.lean = 0;
    this.spinExtra = 0;
    this.yaw = 0;

    this.motion = null;
    this.motionT = 0;
    this.motionSaved = new Map();

    this.look = { ...LOOK_DEFAULT };
    this.figure = { height: 0.5, weight: 0.5, curves: 0.5, shoulders: 0.5, bust: 0.5, legs: 0.5 };
    this.baseScale = 1.64;
  }

  findBone(keys) {
    for (const b of this.boneList) {
      const n = norm(b.name);
      if (keys.some((k) => n.includes(k))) return b;
    }
    return null;
  }

  // Tolerant garment lookup: wrapper parents, suffixed and duplicated names,
  // and a mesh must really carry a hide target to be accepted.
  findGarment(root, slot) {
    const hits = [];
    root.traverse((o) => {
      if (!o.isMesh) return;
      const n = norm(o.name);
      const p = norm(o.parent && o.parent.name);
      if (!n.startsWith(slot) && !p.startsWith(slot) && !n.includes(slot)) return;
      if (o.morphTargetDictionary && typeof o.morphTargetDictionary.hide === 'number') hits.push(o);
    });
    if (!hits.length) return null;
    hits.sort((a, b) => Number(!norm(a.name).startsWith(slot)) - Number(!norm(b.name).startsWith(slot)));
    return hits[0];
  }

  makeHideTarget(geom) {
    const n = geom.attributes.position.count;
    geom.morphAttributes.position = [new THREE.BufferAttribute(new Float32Array(n * 3), 3)];
    return geom;
  }

  garmentMaterial(color) {
    return new THREE.MeshStandardMaterial({
      color: new THREE.Color(color),
      roughness: 0.85,
      metalness: 0.03,
      transparent: true,
      opacity: 1,
      side: THREE.DoubleSide
    });
  }

  attachTo(bone, mesh, offset) {
    if (!bone) return false;
    const p = new THREE.Vector3();
    bone.getWorldPosition(p);
    p.add(offset);
    mesh.position.copy(p);
    this.root.updateMatrixWorld(true);
    bone.attach(mesh);
    return true;
  }

  buildGarment(slot) {
    const H = this.baseScale;
    let geom;
    let bone;
    const offset = new THREE.Vector3();
    let color = this.look.top;

    switch (slot) {
      case 'shirt':
        geom = new THREE.CylinderGeometry(0.072 * H, 0.086 * H, 0.25 * H, 22, 1, true);
        bone = this.bones.chest || this.bones.spine;
        offset.set(0, 0.015 * H, 0);
        color = this.look.top;
        break;
      case 'bra':
        geom = new THREE.CylinderGeometry(0.075 * H, 0.075 * H, 0.085 * H, 22, 1, true);
        bone = this.bones.chest || this.bones.spine;
        offset.set(0, -0.045 * H, 0);
        color = '#e8d9f2';
        break;
      case 'skirt':
        geom = new THREE.CylinderGeometry(0.085 * H, 0.16 * H, 0.2 * H, 26, 1, true);
        bone = this.bones.hips;
        offset.set(0, -0.1 * H, 0);
        color = '#d68ab0';
        break;
      case 'pants':
        geom = new THREE.CylinderGeometry(0.048 * H, 0.038 * H, 0.22 * H, 16, 1, true);
        bone = this.bones.lThigh || this.bones.hips;
        offset.set(0, -0.09 * H, 0);
        color = this.look.bottom;
        break;
      case 'panties':
        geom = new THREE.CylinderGeometry(0.088 * H, 0.098 * H, 0.095 * H, 22, 1, true);
        bone = this.bones.hips;
        offset.set(0, -0.02 * H, 0);
        color = '#f3c7dc';
        break;
      default:
        return null;
    }

    if (!bone) return null;
    this.makeHideTarget(geom);
    const mesh = new THREE.Mesh(geom, this.garmentMaterial(color));
    mesh.name = 'garment_' + slot;
    mesh.updateMorphTargets();
    mesh.frustumCulled = false;
    if (!this.attachTo(bone, mesh, offset)) return null;

    if (slot === 'pants' && this.bones.rThigh) {
      const g2 = new THREE.CylinderGeometry(0.048 * H, 0.038 * H, 0.22 * H, 16, 1, true);
      this.makeHideTarget(g2);
      const second = new THREE.Mesh(g2, mesh.material);
      second.name = 'garment_pants_r';
      second.updateMorphTargets();
      second.frustumCulled = false;
      this.attachTo(this.bones.rThigh, second, new THREE.Vector3(0, -0.09 * H, 0));
      mesh.userData.twin = second;
    }

    return { mesh, index: 0, target: 0, speed: 0.9, built: true };
  }

  buildEyes() {
    const head = this.bones.head;
    if (!head) return;
    const H = this.baseScale;
    const eyeGeo = new THREE.SphereGeometry(0.019 * H, 14, 12);
    const white = new THREE.MeshStandardMaterial({ color: 0xf6f2f4, roughness: 0.35 });
    const iris = new THREE.MeshStandardMaterial({ color: new THREE.Color(this.look.eye), roughness: 0.25 });
    this.details.eyes = [];
    for (const side of [-1, 1]) {
      const whiteMesh = new THREE.Mesh(eyeGeo, white);
      this.attachTo(head, whiteMesh, new THREE.Vector3(side * 0.032 * H, -0.012 * H, 0.062 * H));
      const irisMesh = new THREE.Mesh(new THREE.SphereGeometry(0.011 * H, 12, 10), iris);
      this.attachTo(head, irisMesh, new THREE.Vector3(side * 0.032 * H, -0.012 * H, 0.074 * H));
      const lid = new THREE.Mesh(
        new THREE.SphereGeometry(0.0205 * H, 14, 12, 0, Math.PI * 2, 0, Math.PI / 2),
        new THREE.MeshStandardMaterial({ color: new THREE.Color(this.look.skin), roughness: 0.7 })
      );
      this.attachTo(head, lid, new THREE.Vector3(side * 0.032 * H, -0.008 * H, 0.061 * H));
      this.details.eyes.push({ white: whiteMesh, iris: irisMesh, lid });
    }
  }

  buildDetail() {
    const H = this.baseScale;
    const skinMat = new THREE.MeshStandardMaterial({ color: new THREE.Color(this.look.skin), roughness: 0.72 });
    const pinkMat = new THREE.MeshStandardMaterial({ color: 0xd98a92, roughness: 0.6 });
    this.details.skinMat = skinMat;
    this.details.pinkMat = pinkMat;

    const chest = this.bones.chest || this.bones.spine;
    if (chest) {
      this.details.nipples = [];
      for (const side of [-1, 1]) {
        const n = new THREE.Mesh(new THREE.CircleGeometry(0.013 * H, 14), pinkMat);
        n.rotation.y = Math.PI;
        this.attachTo(chest, n, new THREE.Vector3(side * 0.043 * H, 0.012 * H, 0.062 * H));
        this.details.nipples.push(n);
      }
    }
    const spine = this.bones.spine || this.bones.hips;
    if (spine) {
      const navel = new THREE.Mesh(
        new THREE.CircleGeometry(0.008 * H, 12),
        new THREE.MeshStandardMaterial({ color: 0xb98a80, roughness: 0.8 })
      );
      this.attachTo(spine, navel, new THREE.Vector3(0, -0.06 * H, 0.068 * H));
      this.details.navel = navel;
    }
    if (this.bones.hips) {
      const groin = new THREE.Mesh(
        new THREE.SphereGeometry(0.03 * H, 16, 12),
        new THREE.MeshStandardMaterial({ color: 0xe8b6ae, roughness: 0.75 })
      );
      groin.scale.set(1, 0.55, 0.75);
      this.attachTo(this.bones.hips, groin, new THREE.Vector3(0, -0.055 * H, 0.045 * H));
      this.details.groin = groin;
    }
  }

  async load(url) {
    if (this.model) {
      this.root.remove(this.model);
      this.model = null;
    }
    this.garments = {};
    this.details = {};
    this.ready = false;

    const gltf = await new Promise((resolve, reject) => {
      const loader = new GLTFLoader();
      loader.setMeshoptDecoder(MeshoptDecoder);
      loader.load(url, resolve, undefined, reject);
    });
    const model = gltf.scene;

    model.updateMatrixWorld(true);
    const box = new THREE.Box3().setFromObject(model);
    const rawH = Math.max(box.max.y - box.min.y, 0.001);
    this.baseScale = 1.64;
    model.scale.setScalar(this.baseScale / rawH);
    model.updateMatrixWorld(true);

    const sized = new THREE.Box3().setFromObject(model);
    model.position.y -= sized.min.y;
    model.position.x -= (sized.max.x + sized.min.x) / 2;
    model.updateMatrixWorld(true);

    this.boneList = [];
    model.traverse((o) => {
      if (o.isBone) this.boneList.push(o);
      if (o.isMesh) {
        o.frustumCulled = false;
        if (o.morphTargetDictionary && !o.morphTargetInfluences) o.updateMorphTargets();
      }
    });

    this.root.add(model);
    this.model = model;
    this.root.updateMatrixWorld(true);

    this.bones = {};
    for (const key of Object.keys(HINTS)) this.bones[key] = this.findBone(HINTS[key]);

    this.mouthMesh = null;
    this.mouthIndex = -1;
    model.traverse((o) => {
      if (!o.isMesh || !o.morphTargetDictionary) return;
      if (this.mouthIndex < 0 && typeof o.morphTargetDictionary.mouthOpen === 'number') {
        this.mouthMesh = o;
        this.mouthIndex = o.morphTargetDictionary.mouthOpen;
      }
    });

    this.hasSeparateClothes = false;
    for (const slot of SLOTS) {
      const found = this.findGarment(model, slot);
      if (found) {
        found.frustumCulled = false;
        if (found.material) {
          found.material.transparent = true;
          found.material.side = THREE.DoubleSide;
        }
        this.garments[slot] = {
          mesh: found,
          index: found.morphTargetDictionary.hide,
          target: 0,
          speed: 0.9
        };
        this.hasSeparateClothes = true;
      } else {
        const built = this.buildGarment(slot);
        if (built) this.garments[slot] = built;
      }
    }

    this.buildEyes();
    this.buildDetail();
    this.playMotion('idle');
    this.ready = true;
    return this;
  }

  garmentOn(slot) {
    const g = this.garments[slot];
    if (!g) return false;
    return g.target < 0.5;
  }

  setHide(slot, value, msPerUnit) {
    const g = this.garments[slot];
    if (!g) return;
    g.target = value;
    g.speed = Math.max(0.05, 1000 / Math.max(msPerUnit || 900, 1) / 1000);
  }

  shift() {
    this.shiftImpulse = 0.05;
  }

  down(k) {
    this.downAmount = 0.02 * k;
  }

  lookUp(k) {
    this.lookUpTarget = k;
  }

  stepCloser() {
    this.stepTarget = Math.min(this.stepTarget + 0.06, 0.22);
  }

  stepBack() {
    this.stepTarget = 0;
  }

  playMotion(name) {
    const m = MOTIONS[name];
    if (!m) return false;
    this.restoreMotion();
    this.motion = m;
    this.motionT = 0;
    for (const k of Object.keys(this.bones)) {
      const b = this.bones[k];
      if (!b) continue;
      this.motionSaved.set(b, { q: b.quaternion.clone(), p: b.position.clone() });
    }
    return true;
  }

  restoreMotion() {
    for (const [b, saved] of this.motionSaved) {
      b.quaternion.copy(saved.q);
      b.position.copy(saved.p);
    }
    this.motionSaved.clear();
    this.motion = null;
    this.spinExtra = 0;
    this.lean = 0;
  }

  tint(key, hex) {
    this.look[key] = hex;
    const c = new THREE.Color(hex);
    if (key === 'top' || key === 'bottom') {
      for (const slot of SLOTS) {
        const g = this.garments[slot];
        if (!g) continue;
        if (slot === 'bra' || slot === 'panties') continue;
        g.mesh.material.color.copy(c);
        if (g.mesh.userData.twin) g.mesh.userData.twin.material.color.copy(c);
      }
    }
    if (key === 'skin') {
      if (this.model) {
        this.model.traverse((o) => {
          if (!o.isMesh) return;
          const n = norm(o.name);
          if (n.includes('eye') || n.includes('shirt') || n.includes('bra') ||
              n.includes('skirt') || n.includes('pant') || n.includes('shoes')) return;
          if (o.material && o.material.color) o.material.color.copy(c);
        });
      }
      if (this.details.skinMat) this.details.skinMat.color.copy(c);
      if (this.details.eyes) for (const e of this.details.eyes) e.lid.material.color.copy(c);
    }
    if (key === 'eye' && this.details.eyes) {
      for (const e of this.details.eyes) e.iris.material.color.copy(c);
    }
  }

  applyFigure(f) {
    this.figure = { ...this.figure, ...f };
    if (this.model) this.model.scale.setScalar((this.baseScale / 1.64) * (0.94 + this.figure.height * 0.12));
    const legs = 0.94 + this.figure.legs * 0.12;
    if (this.bones.lThigh) this.bones.lThigh.scale.y = legs;
    if (this.bones.rThigh) this.bones.rThigh.scale.y = legs;
    if (this.bones.spine) {
      this.bones.spine.scale.set(0.94 + this.figure.weight * 0.12, 1, 0.94 + this.figure.weight * 0.2);
    }
    if (this.bones.hips) {
      this.bones.hips.scale.set(0.94 + this.figure.curves * 0.14, 1, 0.94 + this.figure.curves * 0.14);
    }
    const sh = 0.94 + this.figure.shoulders * 0.12;
    if (this.bones.lShoulder) this.bones.lShoulder.scale.setScalar(sh);
    if (this.bones.rShoulder) this.bones.rShoulder.scale.setScalar(sh);
    if (this.details.nipples) {
      const s = 0.9 + this.figure.bust * 0.35;
      for (const n of this.details.nipples) n.scale.setScalar(s);
    }
  }

  setSpeaking(on) {
    this.speaking = on;
    if (!on) this.mouthOpen = 0;
  }

  update(dt) {
    this.t += dt;

    // blink
    this.blinkTimer -= dt;
    if (this.blinkTimer <= 0) {
      this.blinkTimer = 2.2 + Math.random() * 2.6;
      this.blink = 1;
    }
    this.blink = Math.max(0, this.blink - dt * 5.5);
    const blinkAmount = this.blink > 0 ? Math.sin(Math.min(this.blink, 1) * Math.PI) : 0;
    if (this.mouthMesh && this.mouthMesh.morphTargetDictionary) {
      const i = this.mouthMesh.morphTargetDictionary.blink;
      if (typeof i === 'number') this.mouthMesh.morphTargetInfluences[i] = blinkAmount;
    }
    if (this.details.eyes) {
      for (const e of this.details.eyes) {
        const s = 1 - blinkAmount * 0.92;
        e.lid.scale.set(1, Math.max(0.06, s), 1);
        e.white.scale.set(1, Math.max(0.08, s), 1);
        e.iris.scale.set(1, Math.max(0.08, s), 1);
      }
    }

    // lip sync
    if (this.speaking && this.t - this.lastMouth > 0.11) {
      this.lastMouth = this.t;
      this.mouthOpen = Math.random() * 0.65 + 0.15;
    } else if (!this.speaking) {
      this.mouthOpen = Math.max(0, this.mouthOpen - dt * 4);
    }
    if (this.mouthMesh && this.mouthIndex >= 0) {
      this.mouthMesh.morphTargetInfluences[this.mouthIndex] = this.mouthOpen;
    }

    // garments
    for (const slot of SLOTS) {
      const g = this.garments[slot];
      if (!g) continue;
      const arr = g.mesh.morphTargetInfluences;
      const idx = g.index || 0;
      const cur = arr ? arr[idx] || 0 : 0;
      const next = cur + (g.target - cur) * Math.min(1, dt * (g.speed || 1) * 3.2);
      if (arr) arr[idx] = next;
      const op = 1 - next;
      g.mesh.material.opacity = op;
      g.mesh.visible = op > 0.02;
      if (g.mesh.userData.twin) {
        g.mesh.userData.twin.material.opacity = op;
        g.mesh.userData.twin.visible = op > 0.02;
        const twinArr = g.mesh.userData.twin.morphTargetInfluences;
        if (twinArr) twinArr[idx] = next;
      }
    }

    // look up + step + lean
    this.lookUpAmount += (this.lookUpTarget - this.lookUpAmount) * Math.min(1, dt * 3);
    this.step += (this.stepTarget - this.step) * Math.min(1, dt * 2.2);
    this.root.position.z = this.step + this.lean;
    this.root.position.x = this.shiftImpulse ? Math.sin(this.t * 9) * this.shiftImpulse : 0;
    if (this.shiftImpulse) this.shiftImpulse = Math.max(0, this.shiftImpulse - dt * 0.12);
    if (this.bones.head) this.bones.head.rotation.x = -0.28 * this.lookUpAmount;

    // motion
    if (this.motion) {
      this.motionT += dt;
      this.motion.apply(this, this.motionT);
      if (this.motion.dur > 0 && this.motionT > this.motion.dur) {
        this.restoreMotion();
        this.playMotion('idle');
      }
    }
    this.root.rotation.y = this.yaw + this.spinExtra;
    const breath = 1 + Math.sin(this.t * 1.6) * 0.006 + this.mouthOpen * 0.002;
    if (this.bones.spine) this.bones.spine.scale.y = breath;
  }
}
