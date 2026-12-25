#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
(cd frontend && npm ci && npm test && npm run build)
(cd backend && sh mvnw clean package)
cp backend/target/Career-Match.jar .
