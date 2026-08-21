(function () {
  var filterBtns = document.querySelectorAll("[data-role-filter]");
  var events = Array.prototype.slice.call(document.querySelectorAll(".cal-event[data-role]"));
  var filter = "all";

  if (!events.length) return;

  function applyFilter() {
    events.forEach(function (el) {
      var role = el.getAttribute("data-role");
      var show = filter === "all" || role === filter;
      el.hidden = !show;
    });
  }

  filterBtns.forEach(function (btn) {
    btn.addEventListener("click", function () {
      filter = btn.getAttribute("data-role-filter");
      filterBtns.forEach(function (b) {
        var active = b === btn;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-pressed", active ? "true" : "false");
      });
      applyFilter();
    });
  });
})();
