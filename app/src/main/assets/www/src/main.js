import * as THREE from 'three';
import { Body } from './body.js';
import { Undress } from './undress.js';

const bridge = () => (window.MeeraAndroid ? window.MeeraAndroid : null);

const ui = {
  toast(msg) { const b = bridge(); if (b) b.toast(String(msg)); },
  say(msg) { if (msg) { const b = bridge(); if (b) b.say(String(msg)); } }
};

const renderer = new THREE.WebGLRenderer({ antialias: true, alpha: false });
renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
renderer.setSize(window.innerWidth, window.innerHeight);
renderer.outputColorSpace = THREE.SRGBColorSpace;
document.body.appendChild(renderer.domElement);

const scene = new THREE.Scene();
scene.background = new THREE.Color(0x0b0910);

const camera = new THREE.PerspectiveCamera(38, window.innerWidth / window.innerHeight, 0.05, 40);
let distance = 2.35;
function placeCamera() {
  camera.position.set(0, 1.02, distance);
  camera.lookAt(0, 0.95, 0);
}
placeCamera();

const hemi = new THREE.HemisphereLight(0xd9c8ff, 0x2a2233, 1.15);
scene.add(hemi);
const key = new THREE.DirectionalLight(0xfff2f6, 1.5);
key.position.set(0.9, 2.4, 2.1);
scene.add(key);
const rim = new THREE.DirectionalLight(0xa98cff, 0.9);
rim.position.set(-1.4, 1.6, -1.6);
scene.add(rim);
const soft = new THREE.PointLight(0xffd9e8, 0.7, 6);
soft.position.set(0, 1.4, 1.6);
scene.add(soft);

const body = new Body(scene);
const undress = new Undress(body, ui);

let dragging = false;
let lastX = 0;
let pinchStart = 0;
let pinchDistance = 0;

const canvas = renderer.domElement;
canvas.addEventListener('pointerdown', (e) => { dragging = true; lastX = e.clientX; });
canvas.addEventListener('pointermove', (e) => {
  if (!dragging) return;
  body.yaw += (e.clientX - lastX) * 0.008;
  lastX = e.clientX;
});
canvas.addEventListener('pointerup', () => { dragging = false; });
canvas.addEventListener('pointercancel', () => { dragging = false; });
canvas.addEventListener('touchstart', (e) => {
  if (e.touches.length === 2) {
    pinchStart = Math.hypot(
      e.touches[0].clientX - e.touches[1].clientX,
      e.touches[0].clientY - e.touches[1].clientY
    );
    pinchDistance = distance;
  }
}, { passive: true });
canvas.addEventListener('touchmove', (e) => {
  if (e.touches.length === 2 && pinchStart > 0) {
    const d = Math.hypot(
      e.touches[0].clientX - e.touches[1].clientX,
      e.touches[0].clientY - e.touches[1].clientY
    );
    distance = Math.min(3.6, Math.max(1.15, pinchDistance * (pinchStart / Math.max(d, 1))));
    placeCamera();
  }
}, { passive: true });

window.addEventListener('resize', () => {
  camera.aspect = window.innerWidth / window.innerHeight;
  camera.updateProjectionMatrix();
  renderer.setSize(window.innerWidth, window.innerHeight);
});

let loaded = false;
const clock = new THREE.Clock();

function loop() {
  const dt = Math.min(clock.getDelta(), 0.05);
  if (loaded) body.update(dt);
  renderer.render(scene, camera);
  requestAnimationFrame(loop);
}

window.meera = {
  async load(file) {
    try {
      await body.load('./models/' + file + '.glb');
      loaded = true;
      const b = bridge();
      if (b) b.ready();
    } catch (err) {
      const b = bridge();
      if (b) b.failed(String(err && err.message ? err.message : err));
    }
  },
  async loadOwn(url) {
    try {
      await body.load(url);
      loaded = true;
      const b = bridge();
      if (b) b.ready();
    } catch (err) {
      const b = bridge();
      if (b) b.failed(String(err && err.message ? err.message : err));
    }
  },
  undress() { undress.undress(); },
  seduce() { undress.seduce(); },
  dress() { undress.dress(); },
  motion(name) { body.playMotion(name); },
  look(json) {
    try {
      const o = typeof json === 'string' ? JSON.parse(json) : json;
      Object.keys(o || {}).forEach((k) => body.tint(k, o[k]));
    } catch (e) { /* ignore bad colour payloads */ }
  },
  figure(json) {
    try {
      const o = typeof json === 'string' ? JSON.parse(json) : json;
      body.applyFigure(o || {});
    } catch (e) { /* ignore */ }
  },
  speaking(on) { body.setSpeaking(!!on); },
  reset() { body.stepBack(); undress.dress(); }
};

loop();
requestAnimationFrame(() => {
  const b = bridge();
  if (b) b.pageReady();
});
