document.querySelectorAll('form[data-confirm]').forEach(form => form.addEventListener('submit', e => {if (!window.confirm(form.dataset.confirm)) e.preventDefault();}));
const print = document.getElementById('print-report'); if (print) print.addEventListener('click', () => window.print());
const refresh = document.getElementById('auto-refresh');
if (refresh) {
  refresh.checked = sessionStorage.getItem('clinic-refresh') === 'true';
  refresh.addEventListener('change', () => sessionStorage.setItem('clinic-refresh', String(refresh.checked)));
  setInterval(() => {if(refresh.checked && !document.hidden && !document.activeElement.matches('input, select, button, textarea')) location.reload();}, 10000);
}
