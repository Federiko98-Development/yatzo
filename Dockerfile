# The web client is built beforehand (see .github/workflows/ci.yml):
#   cd app && ./gradlew :webApp:composeCompatibilityBrowserDistribution

FROM golang:1.27-alpine AS server
WORKDIR /src
COPY server/go.mod server/go.sum ./
RUN go mod download
COPY server/ ./
ARG VERSION=dev
RUN CGO_ENABLED=0 go build -trimpath -ldflags "-s -w -X main.version=${VERSION}" -o /yatzo ./cmd/yatzo

FROM alpine:3.23 AS web
RUN apk add --no-cache brotli
COPY app/webApp/build/dist/composeWebCompatibility/productionExecutable/ /web/
# Compress once here instead of on every request.
RUN find /web -type f -size +1k | xargs -P 4 -n 1 gzip -9 -k \
 && find /web -type f -size +1k -not -name '*.gz' | xargs -P 4 -n 1 brotli -q 11 -k

FROM gcr.io/distroless/static-debian12:nonroot
LABEL org.opencontainers.image.source="https://github.com/Federiko98-Development/yatzo" \
      org.opencontainers.image.licenses="MIT"
COPY --from=server /yatzo /yatzo
COPY --from=web /web /web
ENV YATZO_WEB_DIR=/web
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 CMD ["/yatzo", "-healthcheck"]
ENTRYPOINT ["/yatzo"]
