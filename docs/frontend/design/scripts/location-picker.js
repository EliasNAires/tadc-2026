(function () {
  var places = [
    { name: "Parque Centenario, Caballito", lat: -34.6065, lng: -58.4356 },
    { name: "Palermo Lakes, Palermo", lat: -34.5705, lng: -58.4234 },
    { name: "Costanera Sur, Puerto Madero", lat: -34.6092, lng: -58.3518 },
    { name: "Plaza de Mayo, Monserrat", lat: -34.6083, lng: -58.3712 },
  ];

  var modeBtns = document.querySelectorAll(".location-mode-btn");
  var searchPanel = document.getElementById("location-search-panel");
  var mapHint = document.getElementById("location-map-hint");
  var queryInput = document.getElementById("location_query");
  var searchBtn = document.getElementById("location-search-btn");
  var suggestions = document.getElementById("location-suggestions");
  var mapEl = document.getElementById("location-map");
  var selectedBox = document.getElementById("location-selected");
  var nameDisplay = document.getElementById("location_name_display");
  var nameInput = document.getElementById("location_name");
  var latInput = document.getElementById("latitude");
  var lngInput = document.getElementById("longitude");
  var mode = "search";
  var marker = null;

  if (!mapEl || typeof L === "undefined") return;

  var map = L.map(mapEl, {
    zoomControl: true,
    attributionControl: true,
  }).setView([-34.6037, -58.3816], 12);

  L.tileLayer("https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png", {
    attribution:
      '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors &copy; <a href="https://carto.com/attributions">CARTO</a>',
    subdomains: "abcd",
    maxZoom: 20,
  }).addTo(map);

  // Leaflet needs a redraw after layout
  setTimeout(function () {
    map.invalidateSize();
  }, 0);
  window.addEventListener("resize", function () {
    map.invalidateSize();
  });

  function setMode(next) {
    mode = next;
    modeBtns.forEach(function (btn) {
      var active = btn.getAttribute("data-mode") === next;
      btn.classList.toggle("is-active", active);
      btn.setAttribute("aria-pressed", active ? "true" : "false");
    });
    if (searchPanel) searchPanel.hidden = next !== "search";
    if (mapHint) mapHint.hidden = next !== "map";
    if (suggestions) suggestions.hidden = true;
    mapEl.classList.toggle("is-pickable", next === "map");
    setTimeout(function () {
      map.invalidateSize();
    }, 0);
  }

  function applyLocation(place) {
    nameInput.value = place.name;
    latInput.value = String(place.lat);
    lngInput.value = String(place.lng);
    nameDisplay.textContent = place.name;
    selectedBox.hidden = false;

    var latLng = [place.lat, place.lng];
    if (marker) {
      marker.setLatLng(latLng);
    } else {
      marker = L.marker(latLng).addTo(map);
    }
    map.setView(latLng, Math.max(map.getZoom(), 14));
  }

  function showSuggestions(list) {
    suggestions.innerHTML = "";
    if (!list.length) {
      suggestions.hidden = true;
      return;
    }
    list.forEach(function (place) {
      var li = document.createElement("li");
      var btn = document.createElement("button");
      btn.type = "button";
      btn.textContent = place.name;
      btn.addEventListener("click", function () {
        applyLocation(place);
        queryInput.value = place.name;
        suggestions.hidden = true;
      });
      li.appendChild(btn);
      suggestions.appendChild(li);
    });
    suggestions.hidden = false;
  }

  function runSearch() {
    var q = (queryInput.value || "").trim().toLowerCase();
    if (!q) {
      showSuggestions(places);
      return;
    }
    var filtered = places.filter(function (p) {
      return p.name.toLowerCase().indexOf(q) !== -1;
    });
    showSuggestions(filtered.length ? filtered : places.slice(0, 2));
  }

  modeBtns.forEach(function (btn) {
    btn.addEventListener("click", function () {
      setMode(btn.getAttribute("data-mode"));
    });
  });

  if (searchBtn) searchBtn.addEventListener("click", runSearch);
  if (queryInput) {
    queryInput.addEventListener("keydown", function (event) {
      if (event.key === "Enter") {
        event.preventDefault();
        runSearch();
      }
    });
    queryInput.addEventListener("input", function () {
      if (mode === "search" && queryInput.value.trim().length >= 2) runSearch();
    });
  }

  map.on("click", function (event) {
    if (mode !== "map") return;
    var lat = Math.round(event.latlng.lat * 10000) / 10000;
    var lng = Math.round(event.latlng.lng * 10000) / 10000;
    applyLocation({
      name: "Punto en el mapa",
      lat: lat,
      lng: lng,
    });
  });

  setMode("search");
})();
