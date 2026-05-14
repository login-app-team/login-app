# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

# 프로젝트 개요
드라마·영화 감상 기록 및 추천 서비스
Team Log-In (문정윤 - 기획·프론트엔드 담당)

# 기술 스택
- Android (Kotlin)
- Min SDK: 24 / Target SDK: 36
- TMDB API (콘텐츠 검색 및 추천)
- UI: XML layouts + ConstraintLayout (no Jetpack Compose)
- 추천 시스템: 콘텐츠 기반(CB) → 하이브리드 → 협업 필터링(CF) 단계적 고도화

# 주요 화면 구성 (View)
- HomeView: 이전 기록 노출, TMDB 기반 콘텐츠 추천
- 검색View: 텍스트 검색, 콘텐츠 추천 노출
- 콘텐츠 상세View: 작품 정보, 명장면 기록, 회차별 기록, 총평
- 아카이빙View: 기록 완료/시청 중 드라마·영화 목록
- 추천View: TMDB·타인 기반 추천, 개인 맞춤 추천
- MyPage: 프로필, 설정, 로그인/탈퇴

# 핵심 기능
- 명장면 기록: 카메라 촬영 or 갤러리 사진으로 시간대 자동 인식
- 회차별 기록: 감정 chips 선택 + textfield 입력
- 총평 기록: 감정 기록 + 총평 텍스트
- 콘텐츠 추천: TMDB API 활용

# MVP 개발 우선순위
1. 총평 기록 (콘텐츠 선택 + 감상평)
2. 감상평 방식 결정 (평문 or 가이드)
3. 명장면 기록
4. 추천 시스템 (기본 → 고도화)
5. 로그인/회원가입 (가장 나중)

# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

# 프로젝트 개요
드라마·영화 감상 기록 및 추천 서비스
Team Log-In (문정윤 - 기획·프론트엔드 담당)

# 기술 스택
- Android (Kotlin)
- Min SDK: 24 / Target SDK: 36
- TMDB API (콘텐츠 검색 및 추천)
- UI: XML layouts + ConstraintLayout (no Jetpack Compose)
- 추천 시스템: 콘텐츠 기반(CB) → 하이브리드 → 협업 필터링(CF) 단계적 고도화

# 주요 화면 구성 (View)
- HomeView: 이전 기록 노출, TMDB 기반 콘텐츠 추천
- 검색View: 텍스트 검색, 콘텐츠 추천 노출
- 콘텐츠 상세View: 작품 정보, 명장면 기록, 회차별 기록, 총평
- 아카이빙View: 기록 완료/시청 중 드라마·영화 목록
- 추천View: TMDB·타인 기반 추천, 개인 맞춤 추천
- MyPage: 프로필, 설정, 로그인/탈퇴

# 핵심 기능
- 명장면 기록: 카메라 촬영 or 갤러리 사진으로 시간대 자동 인식
- 회차별 기록: 감정 chips 선택 + textfield 입력
- 총평 기록: 감정 기록 + 총평 텍스트
- 콘텐츠 추천: TMDB API 활용

# MVP 개발 우선순위
1. 총평 기록 (콘텐츠 선택 + 감상평)
2. 감상평 방식 결정 (평문 or 가이드)
3. 명장면 기록
4. 추천 시스템 (기본 → 고도화)
5. 로그인/회원가입 (가장 나중)

# 디자인 시스템
- Primary Color: #FF8E79
- Font: Pretendard
- MCP Figma 연결됨

# Build Commands (Windows)
- gradlew.bat assembleDebug
- gradlew.bat installDebug
- gradlew.bat test

# 디자인 시스템
- Primary Color: #FF8E79
- Font: Pretendard
- MCP Figma 연결됨

# Build Commands (Windows)
- gradlew.bat assembleDebug
- gradlew.bat installDebug
- gradlew.bat test

# 현재 개발 상태
- TMDB API 미연결 (포스터 이미지, 콘텐츠 정보 아직 못 불러옴)
- API 연결 전까지 포스터는 placeholder 이미지로 대체
- 더미 데이터로 UI 먼저 구현