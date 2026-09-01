(function () {
  var roleBtns = document.querySelectorAll("[data-role-filter]");
  var statusSelect = document.getElementById("status-filter");
  var clearBtn = document.getElementById("clear-filters");
  var cards = Array.prototype.slice.call(document.querySelectorAll(".activity-card[data-role][data-status]"));
  var roleFilter = "all";
  var statusFilter = "active";

  if (!cards.length) return;

  function isActiveStatus(status) {
    return status !== "CANCELADA" && status !== "FINALIZADA";
  }

  function applyFilters() {
    cards.forEach(function (card) {
      var role = card.getAttribute("data-role");
      var status = card.getAttribute("data-status");
      var roleOk = roleFilter === "all" || role === roleFilter;
      var statusOk =
        statusFilter === "all"
          ? true
          : statusFilter === "active"
          ? isActiveStatus(status)
          : status === statusFilter;
      card.hidden = !(roleOk && statusOk);
    });
  }

  roleBtns.forEach(function (btn) {
    btn.addEventListener("click", function () {
      roleFilter = btn.getAttribute("data-role-filter");
      roleBtns.forEach(function (b) {
        var active = b === btn;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-pressed", active ? "true" : "false");
      });
      applyFilters();
    });
  });

  if (statusSelect) {
    statusSelect.addEventListener("change", function () {
      statusFilter = statusSelect.value;
      applyFilters();
    });
  }

  if (clearBtn) {
    clearBtn.addEventListener("click", function () {
      roleFilter = "all";
      statusFilter = "all";
      roleBtns.forEach(function (b, index) {
        var active = index === 0;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-pressed", active ? "true" : "false");
      });
      if (statusSelect) statusSelect.value = "all";
      applyFilters();
    });
  }

  applyFilters();
})();
