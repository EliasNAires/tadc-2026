(function () {
  var form = document.getElementById("create-activity-form");
  var errorEl = document.getElementById("create-form-error");
  var latInput = document.getElementById("latitude");
  var lngInput = document.getElementById("longitude");
  var locationNameInput = document.getElementById("locationName");
  var minParticipantsInput = document.getElementById("minParticipants");
  var maxParticipantsInput = document.getElementById("maxParticipants");
  var requiredQuorumInput = document.getElementById("requiredQuorum");

  if (!form) return;

  function showError(message) {
    if (!errorEl) return;
    errorEl.textContent = message;
    errorEl.hidden = !message;
  }

  form.addEventListener("submit", function (event) {
    showError("");

    if (!latInput.value || !lngInput.value || !locationNameInput.value) {
      event.preventDefault();
      showError("Elegí un punto en el mapa antes de publicar.");
      return;
    }

    var minParticipants = Number(minParticipantsInput.value);
    var maxParticipants = Number(maxParticipantsInput.value);
    var requiredQuorum = Number(requiredQuorumInput.value);

    if (requiredQuorum < minParticipants || requiredQuorum > maxParticipants) {
      event.preventDefault();
      showError(
        "El quórum requerido debe estar entre " +
          minParticipants +
          " y " +
          maxParticipants +
          "."
      );
    }
  });
})();
