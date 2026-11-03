#!/bin/sh
# Siembra la sesion si vino sembrada desde fuera (solo las replicas la montan en /seed, :ro).
# $XDG_CONFIG_HOME es propio de esta replica: no se comparte entre contenedores.
if [ -f /seed/tacs/token.json ]; then
  mkdir -p "$XDG_CONFIG_HOME/tacs"
  cp /seed/tacs/token.json "$XDG_CONFIG_HOME/tacs/"
fi

# El binario solo escucha en 127.0.0.1:9977; socat lo expone en :9978 para el resto del compose.
socat TCP-LISTEN:9978,fork,reuseaddr TCP:127.0.0.1:9977 &

exec /usr/local/bin/tacs
