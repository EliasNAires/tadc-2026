# Proveedor de clima legacy

Imagen Docker del binario heredado que la cátedra entregó en la Entrega 4. **El binario no se versiona**:
para levantar el perfil `legacy`, copiar `tacs-linux-amd64` a `deploy/weather-provider-bins/bin/`
antes de `docker compose ... --profile legacy up --build`.

El contrato que se reconstruyó del binario (rutas, estados, errores y fallas) está en
[`docs/legacy-weather-provider.md`](../../docs/legacy-weather-provider.md).
