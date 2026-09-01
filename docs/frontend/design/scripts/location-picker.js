(function () {
  var NOMINATIM_REVERSE_URL = "https://nominatim.openstreetmap.org/reverse";
  var USER_AGENT = "PlanCast/1.0 (docs-frontend-wireframe)";

  var mapEl = document.getElementById("location-map");
  var selectedBox = document.getElementById("location-selected");
  var nameDisplay = document.getElementById("locationName_display");
  var nameInput = document.getElementById("locationName");
  var latInput = document.getElementById("latitude");
  var lngInput = document.getElementById("longitude");
  var statusEmpty = document.getElementById("location-status-empty");
  var statusLoading = document.getElementById("location-status-loading");
  var marker = null;
  var resolving = false;

  if (!mapEl || typeof L === "undefined") return;

  function roundCoordinate(value) {
    return Math.round(value * 10000) / 10000;
  }

  function formatLocationFallback(lat, lng) {
    return "Ubicación " + lat.toFixed(4) + ", " + lng.toFixed(4);
  }

  function formatDisplayName(displayName) {
    return displayName.split(",").slice(0, 2).join(",").trim();
  }

  /** Adaptador Nominatim (FED-026). Retorna null si falla. */
  function nominatimReverseGeocode(lat, lng) {
    return fetch(
      NOMINATIM_REVERSE_URL +
        "?format=json&lat=" +
        encodeURIComponent(lat) +
        "&lon=" +
        encodeURIComponent(lng) +
        "&zoom=18&addressdetails=1",
      {
        headers: {
          "Accept-Language": "es",
          "User-Agent": USER_AGENT,
        },
      }
    )
      .then(function (res) {
        if (!res.ok) return null;
        return res.json();
      })
      .then(function (data) {
        if (!data || !data.display_name) return null;
        return formatDisplayName(data.display_name);
      })
      .catch(function () {
        return null;
      });
  }

  /** Orquestador: prueba proveedores en orden (hoy solo Nominatim). */
  function reverseGeocode(lat, lng) {
    return nominatimReverseGeocode(lat, lng).then(function (label) {
      return label || formatLocationFallback(lat, lng);
    });
  }

  function setLocationUiState(state) {
    if (statusEmpty) statusEmpty.hidden = state !== "empty";
    if (statusLoading) statusLoading.hidden = state !== "loading";
    if (selectedBox) selectedBox.hidden = state !== "selected";
  }

  function applyLocation(lat, lng, locationName) {
    nameInput.value = locationName;
    latInput.value = String(lat);
    lngInput.value = String(lng);
    nameDisplay.textContent = locationName;
    setLocationUiState("selected");

    var latLng = [lat, lng];
    if (marker) {
      marker.setLatLng(latLng);
    } else {
      marker = L.marker(latLng).addTo(map);
    }
    map.setView(latLng, Math.max(map.getZoom(), 14));
  }

  var map = L.map(mapEl, {
    zoomControl: true,
    attributionControl: true,
  }).setView([-34.6037, -58.3816], 12);

  // Tiles CARTO Voyager (CDN publico). Todavia no pedimos API key de CARTO:
  // depende del dominio final de produccion, que se define en E3.
  L.tileLayer("https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png", {
    attribution:
      '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors &copy; <a href="https://carto.com/attributions">CARTO</a>',
    subdomains: "abcd",
    maxZoom: 20,
  }).addTo(map);

  setTimeout(function () {
    map.invalidateSize();
  }, 0);
  window.addEventListener("resize", function () {
    map.invalidateSize();
  });

  map.on("click", function (event) {
    if (resolving) return;

    var lat = roundCoordinate(event.latlng.lat);
    var lng = roundCoordinate(event.latlng.lng);
    resolving = true;
    setLocationUiState("loading");

    reverseGeocode(lat, lng).then(function (locationName) {
      applyLocation(lat, lng, locationName);
      resolving = false;
    });
  });

  setLocationUiState("empty");
})();
