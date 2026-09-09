(function () {
  var PAGE_SIZE = 4;
  var rows = Array.prototype.slice.call(document.querySelectorAll(".admin-user-row"));
  var pills = document.querySelectorAll("[data-role-filter]");
  var search = document.getElementById("user-search");
  var empty = document.getElementById("users-empty");
  var count = document.getElementById("users-count");
  var pagination = document.getElementById("users-pagination");
  var pageStatus = document.getElementById("users-page-status");
  var prevBtn = document.getElementById("users-page-prev");
  var nextBtn = document.getElementById("users-page-next");
  var roleFilter = "all";
  var page = 0;

  if (!rows.length) return;

  function matchesFilters(row) {
    var q = (search && search.value ? search.value : "").trim().toLowerCase();
    var role = row.getAttribute("data-role");
    var haystack = (row.getAttribute("data-search") || "").toLowerCase();
    var roleOk = roleFilter === "all" || role === roleFilter;
    var qOk = !q || haystack.indexOf(q) !== -1;
    return roleOk && qOk;
  }

  function render() {
    var filtered = rows.filter(matchesFilters);
    var total = filtered.length;
    var pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE));
    if (page > pageCount - 1) page = pageCount - 1;
    if (page < 0) page = 0;

    var start = page * PAGE_SIZE;
    var end = start + PAGE_SIZE;

    rows.forEach(function (row) {
      row.hidden = true;
    });
    filtered.slice(start, end).forEach(function (row) {
      row.hidden = false;
    });

    if (empty) empty.hidden = total > 0;
    if (count) {
      count.textContent =
        total === 1 ? "1 persona registrada" : total + " personas registradas";
    }

    var showPager = total > PAGE_SIZE;
    if (pagination) pagination.hidden = !showPager;
    if (pageStatus) pageStatus.textContent = "Página " + (page + 1) + " de " + pageCount;
    if (prevBtn) prevBtn.disabled = page === 0;
    if (nextBtn) nextBtn.disabled = page >= pageCount - 1;
  }

  function resetAndRender() {
    page = 0;
    render();
  }

  pills.forEach(function (btn) {
    btn.addEventListener("click", function () {
      roleFilter = btn.getAttribute("data-role-filter");
      pills.forEach(function (other) {
        var active = other === btn;
        other.classList.toggle("is-active", active);
        other.setAttribute("aria-pressed", active ? "true" : "false");
      });
      resetAndRender();
    });
  });

  if (search) {
    search.addEventListener("input", resetAndRender);
  }

  if (prevBtn) {
    prevBtn.addEventListener("click", function () {
      if (page === 0) return;
      page -= 1;
      render();
    });
  }

  if (nextBtn) {
    nextBtn.addEventListener("click", function () {
      page += 1;
      render();
    });
  }

  rows.forEach(function (row) {
    var action = row.querySelector("[data-role-action]");
    var badge = row.querySelector("[data-role-badge]");
    if (!action || !badge) return;

    action.addEventListener("click", function () {
      var isAdmin = row.getAttribute("data-role") === "ADMIN";
      var nextRole = isAdmin ? "USER" : "ADMIN";
      row.setAttribute("data-role", nextRole);
      badge.textContent = nextRole === "ADMIN" ? "Administrador" : "Usuario";
      badge.classList.toggle("badge-admin", nextRole === "ADMIN");
      badge.classList.toggle("badge-user", nextRole === "USER");
      action.textContent =
        nextRole === "ADMIN" ? "Quitar administrador" : "Hacer administrador";
      action.classList.toggle("btn-outline", nextRole === "ADMIN");
      action.classList.toggle("btn-primary", nextRole === "USER");
      render();
    });
  });

  render();
})();
