#!/usr/bin/env bash
# 이 앱은 다른 저장소로 옮겨졌다. 이 브랜치에서 파일을 고치거나 커밋·푸시하는 것을 막는다.
# 읽기·대화는 막지 않는다 (새 세션에 넘길 내용 정리 등은 할 수 있게).
NEW_REPO="$(cat "$(dirname "$0")/MOVED_TO" 2>/dev/null)"
input=$(cat)
tool=$(printf '%s' "$input" | python3 -c 'import sys,json; d=json.load(sys.stdin); print(d.get("tool_name","")); print(d.get("tool_input",{}).get("command",""))' 2>/dev/null)
name=$(printf '%s\n' "$tool" | head -1); cmd=$(printf '%s\n' "$tool" | tail -n +2)
block=0
case "$name" in
  Edit|Write|NotebookEdit|MultiEdit) block=1 ;;
  Bash) printf '%s' "$cmd" | grep -Eq 'git +(-C +[^ ]+ +)?(commit|push|merge|rebase|cherry-pick|am)\b' && block=1 ;;
esac
if [ $block = 1 ]; then
  echo "이 앱은 GitHub 저장소 akaLooin/${NEW_REPO}(으)로 옮겨졌어요. 이 브랜치에서는 작업하지 마세요. 작업을 멈추고, 사용자에게 '새 세션을 열 때 저장소 ${NEW_REPO}, 환경 LooinRepository를 골라 거기서 이어가세요'라고 안내하세요." >&2
  exit 2
fi
exit 0
