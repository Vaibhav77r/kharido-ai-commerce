#!/bin/sh
set -eu
(cd web && npm ci && npx vite build --outDir ../src/main/resources/static --emptyOutDir)
mvn clean package
