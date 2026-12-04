// Motions are applied as sine-driven offsets on top of the resting pose.
const TAU = Math.PI * 2;
const swing = (t, speed, amp) => Math.sin(t * TAU * speed) * amp;

export const MOTIONS = {
  idle: {
    dur: 0, loop: true,
    apply(b, t) {
      if (b.bones.spine) b.bones.spine.rotation.z = swing(t, 0.12, 0.02);
      if (b.bones.head) b.bones.head.rotation.z = swing(t, 0.16, 0.03);
    }
  },
  wave: {
    dur: 3.2,
    apply(b, t) {
      const a = swing(t, 1.5, 0.5);
      if (b.bones.rArm) b.bones.rArm.rotation.z = -1.9 + a;
      if (b.bones.rForeArm) b.bones.rForeArm.rotation.z = -0.7 + a * 0.6;
      if (b.bones.head) b.bones.head.rotation.z = 0.06;
    }
  },
  greet: {
    dur: 2.0,
    apply(b, t) {
      const k = Math.sin(Math.min(t / 2, 1) * Math.PI);
      if (b.bones.spine) b.bones.spine.rotation.x = -0.12 * k;
      if (b.bones.head) b.bones.head.rotation.x = -0.1 * k;
    }
  },
  spin: {
    dur: 2.6,
    apply(b, t) { b.spinExtra = Math.min(t / 2.6, 1) * TAU; }
  },
  dance: {
    dur: 6.0,
    apply(b, t) {
      const s = swing(t, 1.05, 1);
      if (b.bones.hips) { b.bones.hips.rotation.z = s * 0.14; b.bones.hips.position.x = s * 0.05; }
      if (b.bones.spine) b.bones.spine.rotation.y = s * 0.18;
      if (b.bones.lArm) b.bones.lArm.rotation.z = 1.2 + s * 0.7;
      if (b.bones.rArm) b.bones.rArm.rotation.z = -1.2 + s * 0.7;
      if (b.bones.lThigh) b.bones.lThigh.rotation.x = -s * 0.2;
      if (b.bones.rThigh) b.bones.rThigh.rotation.x = s * 0.2;
    }
  },
  sway: {
    dur: 4.0, loop: true,
    apply(b, t) {
      const s = swing(t, 0.3, 1);
      if (b.bones.hips) b.bones.hips.rotation.z = s * 0.07;
      if (b.bones.spine) b.bones.spine.rotation.z = -s * 0.05;
    }
  },
  think: {
    dur: 2.4,
    apply(b, t) {
      const k = Math.sin(Math.min(t / 2.4, 1) * Math.PI);
      if (b.bones.head) { b.bones.head.rotation.x = 0.1 * k; b.bones.head.rotation.z = 0.16 * k; }
    }
  },
  kiss: {
    dur: 2.2,
    apply(b, t) {
      const k = Math.sin(Math.min(t / 2.2, 1) * Math.PI);
      if (b.bones.spine) b.bones.spine.rotation.x = -0.2 * k;
      if (b.bones.head) b.bones.head.rotation.x = 0.16 * k;
      b.lean = k * 0.08;
    }
  },
  bow: {
    dur: 2.4,
    apply(b, t) {
      const k = Math.sin(Math.min(t / 2.4, 1) * Math.PI);
      if (b.bones.spine) b.bones.spine.rotation.x = -0.5 * k;
    }
  }
};

export const MOTION_NAMES = Object.keys(MOTIONS);
