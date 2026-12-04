// Slow, ordered undress and seduce. "dress" puts everything back.
const ORDER = ['shirt', 'bra', 'skirt', 'pants', 'panties'];

const LABEL = {
  shirt: 'Shirt, gone.',
  bra: 'Bra… off.',
  skirt: 'Skirt slipping down.',
  pants: 'Pants off.',
  panties: 'And the last piece.'
};

const TEASE = {
  shirt: 'Let me start with my shirt…',
  bra: 'Now the bra. Don\u2019t stare too hard.',
  skirt: 'The skirt next… slowly.',
  pants: 'Pants. All the way down.',
  panties: 'And these. Just for you.'
};

const wait = (ms) => new Promise((r) => setTimeout(r, ms));

export class Undress {
  constructor(body, ui) {
    this.body = body;
    this.ui = ui;
    this.timer = null;
    this.mode = null;
    this.busy = false;
    this.session = 0;
  }

  stop() {
    if (this.timer) clearTimeout(this.timer);
    this.timer = null;
    this.busy = false;
    this.session++;
  }

  firstOn() {
    for (const slot of ORDER) if (this.body.garmentOn(slot)) return slot;
    return null;
  }

  async run(mode) {
    this.stop();
    const my = this.session;
    if (!this.body.hasSeparateClothes) {
      this.ui.toast('Her model has no separate clothes to take off');
      return false;
    }
    const slot0 = this.firstOn();
    if (!slot0) {
      this.ui.say('I\u2019m already undressed.');
      return false;
    }
    this.mode = mode;
    this.busy = true;
    const seduce = mode === 'seduce';
    const gap = seduce ? 4600 : 2600;
    const fade = seduce ? 1600 : 900;

    const step = async () => {
      if (my !== this.session) return;
      const slot = this.firstOn();
      if (!slot) {
        this.busy = false;
        this.mode = null;
        this.ui.say(seduce ? 'There. All of me.' : 'Done.');
        return;
      }
      if (seduce) {
        this.body.lookUp(1);
        this.body.stepCloser();
        await wait(760);
        if (my !== this.session) return;
        this.ui.say(TEASE[slot] || '');
      } else {
        this.ui.say(LABEL[slot] || '');
      }
      this.body.setHide(slot, 1, fade);
      this.body.shift();
      this.body.down(seduce ? 1 : 0.5);
      this.timer = setTimeout(step, gap);
    };

    step();
    return true;
  }

  undress() { return this.run('undress'); }
  seduce() { return this.run('seduce'); }

  dress() {
    this.stop();
    if (!this.body.hasSeparateClothes) {
      this.ui.toast('There are no clothes on her model to put back');
      return false;
    }
    const order = ORDER.slice().reverse();
    order.forEach((slot, i) => {
      setTimeout(() => {
        this.body.setHide(slot, 0, slot === 'panties' ? 1500 : 900);
        if (i === order.length - 1) this.ui.say('Dressed again.');
      }, i * 260);
    });
    this.body.lookUp(0);
    return true;
  }
}
