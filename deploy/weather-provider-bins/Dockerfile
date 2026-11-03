FROM debian:bookworm-slim

RUN apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates wget socat \
    && rm -rf /var/lib/apt/lists/*

COPY bin/tacs-linux-amd64 /usr/local/bin/tacs
RUN chmod +x /usr/local/bin/tacs

COPY entrypoint.sh /usr/local/bin/entrypoint.sh
RUN chmod +x /usr/local/bin/entrypoint.sh

WORKDIR /var/lib/tacs
ENTRYPOINT ["/usr/local/bin/entrypoint.sh"]
