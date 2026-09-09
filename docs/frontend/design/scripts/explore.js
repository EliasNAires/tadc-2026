(function () {
  var PAGE_SIZE = 4;
  var form = document.getElementById("explore-filters");
  var cards = Array.prototype.slice.call(document.querySelectorAll("#explore-list .activity-card"));
  var pills = document.querySelectorAll("[data-type-filter]");
  var locationInput = document.getElementById("explore-location");
  var dateInput = document.getElementById("explore-date");
  var empty = document.getElementById("explore-empty");
  var pagination = document.getElementById("explore-pagination");
  var pageStatus = document.getElementById("explore-page-status");
  var prevBtn = document.getElementById("explore-page-prev");
  var nextBtn = document.getElementById("explore-page-next");
  var typeFilter = "all";
  var locationFilter = "";
  var dateFilter = "";
  var page = 0;

  if (!cards.length) return;

  function matchesFilters(card) {
    var type = card.getAttribute("data-type");
    var location = (card.getAttribute("data-location") || "").toLowerCase();
    var date = card.getAttribute("data-date") || "";
    var typeOk = typeFilter === "all" || type === typeFilter;
    var locationOk = !locationFilter || location.indexOf(locationFilter) !== -1;
    var dateOk = !dateFilter || date === dateFilter;
    return typeOk && locationOk && dateOk;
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

  function applySearch() {
    locationFilter = (locationInput && locationInput.value ? locationInput.value : "")
      .trim()
      .toLowerCase();
    dateFilter = dateInput && dateInput.value ? dateInput.value : "";
    resetAndRender();
  }

  pills.forEach(function (btn) {
    btn.addEventListener("click", function () {
      typeFilter = btn.getAttribute("data-type-filter");
      pills.forEach(function (other) {
        var active = other === btn;
        other.classList.toggle("is-active", active);
        other.setAttribute("aria-pressed", active ? "true" : "false");
      });
      resetAndRender();
    });
  });

  if (form) {
    form.addEventListener("submit", function (event) {
      event.preventDefault();
      applySearch();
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
