#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
echo "After startup visit http://127.0.0.1:9090"
exec java -jar Career-Match.jar --server.port=9090
