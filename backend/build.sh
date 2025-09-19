#!/usr/bin/env bash
set -euo pipefail
mkdir -p build
g++ -std=c++17 -O2 -Wall "$(dirname "$0")/src/main.cpp" -o "$(dirname "$0")/build/algo_runner"
echo "Built: build/algo_runner"