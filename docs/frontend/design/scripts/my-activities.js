(function () {
  var PAGE_SIZE = 4;
  var roleBtns = document.querySelectorAll("[data-role-filter]");
  var statusSelect = document.getElementById("status-filter");
  var clearBtn = document.getElementById("clear-filters");
  var cards = Array.prototype.slice.call(document.querySelectorAll(".activity-card[data-role][data-status]"));
  var empty = document.getElementById("my-activities-empty");
  var pagination = document.getElementById("my-activities-pagination");
  var pageStatus = document.getElementById("my-activities-page-status");
  var prevBtn = document.getElementById("my-activities-page-prev");
  var nextBtn = document.getElementById("my-activities-page-next");
  var roleFilter = "all";
  var statusFilter = "active";
  var page = 0;

  if (!cards.length) return;

  function isActiveStatus(status) {
    return status !== "CANCELADA" && status !== "FINALIZADA";
  }

  function matchesFilters(card) {
    var role = card.getAttribute("data-role");
    var status = card.getAttribute("data-status");
    var roleOk = roleFilter === "all" || role === roleFilter;
    var statusOk =
      statusFilter === "all"
        ? true
        : statusFilter === "active"
        ? isActiveStatus(status)
        : status === statusFilter;
    return roleOk && statusOk;
  }

  function render() {
    var filtered = cards.filter(matchesFilters);
    var total = filtered.length;
    var pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE));
    if (page > pageCount - 1) page = pageCount - 1;
    if (page < 0) page = 0;

    var start = page * PAGE_SIZE;
    var end = start + PAGE_SIZE;

    cards.forEach(function (card) {
      card.hidden = true;
    });
    filtered.slice(start, end).forEach(function (card) {
      card.hidden = false;
    });

    if (empty) empty.hidden = total > 0;
    if (pagination) pagination.hidden = total <= PAGE_SIZE;
    if (pageStatus) pageStatus.textContent = "Página " + (page + 1) + " de " + pageCount;
    if (prevBtn) prevBtn.disabled = page === 0;
    if (nextBtn) nextBtn.disabled = page >= pageCount - 1;
  }

  function resetAndRender() {
    page = 0;
    render();
  }

  roleBtns.forEach(function (btn) {
    btn.addEventListener("click", function () {
      roleFilter = btn.getAttribute("data-role-filter");
      roleBtns.forEach(function (other) {
        var active = other === btn;
        other.classList.toggle("is-active", active);
        other.setAttribute("aria-pressed", active ? "true" : "false");
      });
      resetAndRender();
    });
  });

  if (statusSelect) {
    statusSelect.addEventListener("change", function () {
      statusFilter = statusSelect.value;
      resetAndRender();
    });
  }

  if (clearBtn) {
    clearBtn.addEventListener("click", function () {
      roleFilter = "all";
      statusFilter = "all";
      roleBtns.forEach(function (btn, index) {
        var active = index === 0;
        btn.classList.toggle("is-active", active);
        btn.setAttribute("aria-pressed", active ? "true" : "false");
      });
      if (statusSelect) statusSelect.value = "all";
      resetAndRender();
    });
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

  render();
})();
