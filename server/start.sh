#!/usr/bin/env bash
cd "$(dirname "$0")"
java @user_jvm_args.txt @unix_args.txt nogui
