(function () {
  var openBtn = document.getElementById("user-menu-open");
  var popover = document.getElementById("user-menu");
  if (!openBtn || !popover) return;

  function closeMenu() {
    popover.classList.remove("open");
    openBtn.setAttribute("aria-expanded", "false");
  }

  function openMenu() {
    popover.classList.add("open");
    openBtn.setAttribute("aria-expanded", "true");
  }

  openBtn.addEventListener("click", function (event) {
    event.stopPropagation();
    if (popover.classList.contains("open")) {
      closeMenu();
    } else {
      openMenu();
    }
  });

  document.addEventListener("click", function (event) {
    if (!popover.classList.contains("open")) return;
    if (popover.contains(event.target) || openBtn.contains(event.target)) return;
    closeMenu();
  });

  document.addEventListener("keydown", function (event) {
    if (event.key === "Escape") closeMenu();
  });
})();
