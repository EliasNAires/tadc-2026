(function () {
  var filterBtns = document.querySelectorAll(".notif-filter-btn");
  var items = Array.prototype.slice.call(document.querySelectorAll(".notification-item"));
  var markBtn = document.getElementById("mark-selected-read");
  var emptyMsg = document.getElementById("notifications-empty");
  var filter = "unread";

  if (!items.length) return;

  function updateMarkButton() {
    if (!markBtn) return;
    var selected = items.some(function (item) {
      return !item.hidden && item.querySelector('input[type="checkbox"]')?.checked;
    });
    markBtn.disabled = !selected;
  }

  function applyFilter() {
    var visible = 0;
    items.forEach(function (item) {
      var isRead = item.getAttribute("data-read") === "true";
      var show = filter === "read" ? isRead : !isRead;
      item.hidden = !show;
      if (!show) {
        var cb = item.querySelector('input[type="checkbox"]');
        if (cb) cb.checked = false;
      }
      if (show) visible += 1;
    });
    if (emptyMsg) emptyMsg.hidden = visible > 0;
    updateMarkButton();
  }

  filterBtns.forEach(function (btn) {
    btn.addEventListener("click", function () {
      filter = btn.getAttribute("data-filter");
      filterBtns.forEach(function (b) {
        var active = b === btn;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-pressed", active ? "true" : "false");
      });
      applyFilter();
    });
  });

  items.forEach(function (item) {
    var cb = item.querySelector('input[type="checkbox"]');
    if (cb) cb.addEventListener("change", updateMarkButton);
  });

  if (markBtn) {
    markBtn.addEventListener("click", function () {
      items.forEach(function (item) {
        var cb = item.querySelector('input[type="checkbox"]');
        if (!cb || !cb.checked || item.hidden) return;
        item.setAttribute("data-read", "true");
        item.classList.remove("unread");
        cb.checked = false;
      });
      applyFilter();
    });
  }

  applyFilter();
})();
