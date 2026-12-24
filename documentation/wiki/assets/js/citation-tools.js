(() => {
  const setup = () => {
    document.querySelectorAll('[data-citation-tools] button[hidden]').forEach(button => {
      button.hidden = false;
    });
  };

  // Delegation survives Material's instant page replacements.
  document.addEventListener('click', async event => {
    const button = event.target.closest('[data-copy-citation], [data-citation-toggle]');
    const tools = button?.closest('[data-citation-tools]');
    if (!tools) return;
    const status = tools.querySelector('[role="status"]');

    if (button.hasAttribute('data-citation-toggle')) {
      const panel = document.getElementById(button.getAttribute('aria-controls'));
      panel.hidden = !panel.hidden;
      button.setAttribute('aria-expanded', String(!panel.hidden));
      status.textContent = '';
      return;
    }

    const source = document.getElementById(button.dataset.copyCitation);
    const text = (source.value ?? source.textContent).trim();
    const isBibTeX = source.matches('code');
    try {
      await navigator.clipboard.writeText(text);
      status.textContent = isBibTeX ? 'BibTeX copied.' : 'Citation copied.';
      tools.querySelector('.sp-citation-fallback').hidden = true;
    } catch {
      // A blocked clipboard still leaves a selectable citation for manual copying.
      status.textContent = 'Automatic copying is unavailable. Select and copy the text below.';
      if (isBibTeX) {
        const range = document.createRange();
        range.selectNodeContents(source);
        const selection = window.getSelection();
        selection.removeAllRanges();
        selection.addRange(range);
      } else {
        source.hidden = false;
        source.focus();
        source.select();
      }
    }
  });

  if (typeof document$ !== 'undefined') document$.subscribe(setup);
  else if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', setup, { once: true });
  else setup();
})();
