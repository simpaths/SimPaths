(() => {
  const reduced = window.matchMedia('(prefers-reduced-motion: reduce)');
  let boundExhibit = null;
  let controllers = [];
  let exhibitBindings = null;

  function createSequence(figure) {
    const scenes = [...figure.querySelectorAll('[data-show], [data-emphasize], [data-trace]')];
    const stage = figure.querySelector('.sp-motion-stage');
    const timeWindows = [...figure.querySelectorAll('[data-time-window]')].map(element => ({
      element, width: Number(element.getAttribute('data-reveal-width'))
    }));
    const copy = figure.closest('.sp-feature-exhibit__item').querySelector('.sp-feature-exhibit__body p');
    // SVG font sizes scale with the drawing. Keep their rendered hierarchy tied
    // to the surrounding prose, including at responsive layout changes.
    function fitTypography() {
      const readingSize = parseFloat(getComputedStyle(copy).fontSize);
      stage.querySelectorAll('svg').forEach(svg => {
        const box = svg.getBoundingClientRect();
        const view = svg.viewBox.baseVal;
        const scale = Math.min(box.width / view.width, box.height / view.height);
        if (!(scale > 0)) return;
        for (const [role, ratio] of Object.entries({ label: 0.98, title: 1.08, note: 0.82, axis: 0.76 })) {
          svg.style.setProperty(`--sp-diagram-${role}`, `${(readingSize * ratio / scale).toFixed(3)}px`);
        }
      });
    }
    const typographyObserver = new ResizeObserver(fitTypography);
    typographyObserver.observe(stage);
    // One quiet entrance, then a stable illustration. No looping or playback UI.
    const phaseTimes = [0, 900, 2300];
    const duration = 4500;
    const timeRevealDelay = 450, timeRevealDuration = 3400;
    let step = 0, elapsed = 0, lastTime = 0, frame = 0;
    let active = false, visible = false, complete = false;
    const pausedAnimations = new Set();

    function holdAnimations() {
      // Pause the diagram only so the figure can always finish fading in.
      stage.getAnimations({ subtree: true }).forEach(animation => {
        if (animation.playState === 'running') { animation.pause(); pausedAnimations.add(animation); }
      });
    }

    function releaseAnimations(finish = false) {
      pausedAnimations.forEach(animation => { if (finish) animation.finish(); else animation.play(); });
      pausedAnimations.clear();
    }

    function paintStep(next) {
      step = next;
      figure.dataset.phase = String(step);
      scenes.forEach(element => {
        const includesStep = name => (element.getAttribute(name) || '').split(/\s+/).includes(String(step));
        if (element.hasAttribute('data-show')) {
          const shown = includesStep('data-show');
          element.classList.toggle('is-visible', shown);
          element.setAttribute('aria-hidden', String(!shown));
        }
        if (element.hasAttribute('data-emphasize')) element.classList.toggle('is-emphasized', includesStep('data-emphasize'));
        if (element.hasAttribute('data-trace')) element.classList.toggle('is-tracing', includesStep('data-trace'));
      });
    }

    function paintTime(progress) {
      if (!timeWindows.length) return;
      // Reveal by calendar position, not path length: both series reach each
      // year together and their solid stroke styles stay intact.
      timeWindows.forEach(({ element, width }) => {
        element.setAttribute('width', String(width * progress));
      });
      figure.dataset.trajectoryProgress = progress.toFixed(3);
    }

    function tick(time) {
      frame = 0;
      if (!active || !visible || complete || document.hidden) return;
      // A frame can observe reduced motion before the media query change event.
      if (reduced.matches) return finish();
      if (lastTime) elapsed += Math.min(time - lastTime, 100);
      lastTime = time;
      figure.removeAttribute('data-motion-reset');
      const next = elapsed >= phaseTimes[2] ? 2 : elapsed >= phaseTimes[1] ? 1 : 0;
      if (next !== step) paintStep(next);
      paintTime(Math.min(1, Math.max(0, (elapsed - timeRevealDelay) / timeRevealDuration)));
      if (elapsed >= duration) {
        complete = true;
        figure.dataset.motionState = 'complete';
        return;
      }
      frame = requestAnimationFrame(tick);
    }

    function sync() {
      if (frame) cancelAnimationFrame(frame);
      frame = 0;
      lastTime = 0;
      const running = active && visible && !complete && !document.hidden && !reduced.matches;
      figure.dataset.motionState = complete ? 'complete' : running ? 'playing' : 'waiting';
      if (running) {
        releaseAnimations();
        frame = requestAnimationFrame(tick);
      } else holdAnimations();
    }

    function finish() {
      releaseAnimations(true);
      figure.setAttribute('data-motion-reset', '');
      paintStep(2);
      paintTime(1);
      complete = true;
      sync();
    }

    const observer = new IntersectionObserver(entries => {
      const latest = entries[entries.length - 1];
      visible = latest.isIntersecting && latest.intersectionRatio >= 0.35;
      sync();
    }, { threshold: [0, 0.35] });
    observer.observe(stage);
    paintStep(reduced.matches ? 2 : 0);
    paintTime(reduced.matches ? 1 : 0);

    return {
      activate(isActive) {
        active = isActive;
        if (active) {
          fitTypography();
          releaseAnimations(true);
          figure.setAttribute('data-motion-reset', '');
          complete = reduced.matches;
          elapsed = 0;
          paintStep(complete ? 2 : 0);
          paintTime(complete ? 1 : 0);
        }
        sync();
      },
      sync,
      reduce() { if (reduced.matches) finish(); },
      finish,
      destroy() {
        active = false;
        if (frame) cancelAnimationFrame(frame);
        frame = 0;
        releaseAnimations(true);
        observer.disconnect();
        typographyObserver.disconnect();
      }
    };
  }

  function bindFeatures() {
    const exhibit = document.querySelector('.sp-feature-exhibit');
    if (exhibit === boundExhibit) return;
    exhibitBindings?.abort();
    controllers.forEach(controller => controller.destroy());
    controllers = [];
    boundExhibit = exhibit;
    if (!exhibit) return;
    exhibitBindings = new AbortController();
    const items = [...exhibit.querySelectorAll('.sp-feature-exhibit__item')];
    const triggers = [...exhibit.querySelectorAll('.sp-feature-exhibit__trigger')];
    controllers = items.map(item => createSequence(item.querySelector('.sp-feature-exhibit__visual')));
    const activate = (index, fromUser = false) => {
      exhibit.toggleAttribute('data-open', index >= 0);
      items.forEach((item, i) => {
        const selected = i === index;
        item.toggleAttribute('data-active', selected);
        triggers[i].setAttribute('aria-expanded', String(selected));
        triggers[i].setAttribute('aria-disabled', String(selected));
        item.querySelector('.sp-feature-exhibit__body').hidden = !selected;
        item.querySelector('.sp-feature-exhibit__visual').hidden = !selected;
        controllers[i].activate(selected);
      });
      if (fromUser && index >= 0 && window.matchMedia('(max-width: 1100px)').matches) {
        const headerBottom = document.querySelector('.md-header')?.getBoundingClientRect().bottom || 0;
        if (triggers[index].getBoundingClientRect().top < headerBottom + 16) triggers[index].scrollIntoView({ block: 'start', behavior: reduced.matches ? 'instant' : 'smooth' });
      }
    };
    triggers.forEach((trigger, index) => {
      trigger.addEventListener('click', () => {
        if (trigger.getAttribute('aria-expanded') !== 'true') activate(index, true);
      }, { signal: exhibitBindings.signal });
      trigger.addEventListener('keydown', event => {
        let next;
        if (event.key === 'ArrowDown') next = (index + 1) % triggers.length;
        if (event.key === 'ArrowUp') next = (index + triggers.length - 1) % triggers.length;
        if (event.key === 'Home') next = 0;
        if (event.key === 'End') next = triggers.length - 1;
        if (next !== undefined) { event.preventDefault(); triggers[next].focus(); }
      }, { signal: exhibitBindings.signal });
    });
    activate(0);
    exhibit.classList.add('is-ready');
    exhibit.dataset.bound = 'true';
  }

  document.addEventListener('visibilitychange', () => controllers.forEach(controller => controller.sync()));
  window.addEventListener('beforeprint', () => controllers.forEach(controller => controller.finish()));
  reduced.addEventListener('change', () => controllers.forEach(controller => controller.reduce()));
  if (typeof document$ !== 'undefined') document$.subscribe(bindFeatures);
  else if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', bindFeatures, { once: true });
  else bindFeatures();
  window.addEventListener('pageshow', bindFeatures);
})();
