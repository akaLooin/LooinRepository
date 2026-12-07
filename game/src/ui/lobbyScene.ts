// 디자인 시안의 「차원의 도서관」 장면을 그대로 옮긴 마크업(384×260).
export const LOBBY_SCENE = `
<div style="position: relative; width: 384px; height: 260px; overflow: hidden; border-radius: 8px; background: linear-gradient(90deg, rgba(0,0,0,0.25) 1px, transparent 1px) 0 0/24px 24px, linear-gradient(rgba(0,0,0,0.25) 1px, transparent 1px) 0 0/24px 24px, #1d1828">
    <div style="position: absolute; left: 0; top: 0; width: 384px; height: 104px; background: #3a2416"></div>
    <div style="position: absolute; left: 6px; top: 6px; width: 146px; height: 92px; background: linear-gradient(#4a3020 0 4px, transparent 4px) 0 0/100% 23px, repeating-linear-gradient(90deg, #6a2a3a 0 5px, #2a4a6a 5px 9px, #8a6a2a 9px 12px, #3a2a5a 12px 17px, #0d0b10 17px 18px, #2a5a3a 18px 22px, #7a3a2a 22px 25px, #2a3a5a 25px 30px, #0d0b10 30px 32px)"></div>
    <div style="position: absolute; left: 232px; top: 6px; width: 146px; height: 92px; background: linear-gradient(#4a3020 0 4px, transparent 4px) 0 0/100% 23px, repeating-linear-gradient(90deg, #6a2a3a 0 5px, #2a4a6a 5px 9px, #8a6a2a 9px 12px, #3a2a5a 12px 17px, #0d0b10 17px 18px, #2a5a3a 18px 22px, #7a3a2a 22px 25px, #2a3a5a 25px 30px, #0d0b10 30px 32px)"></div>
    <div style="position: absolute; left: 0; top: 100px; width: 384px; height: 6px; background: #241610"></div>
    <div style="position: absolute; left: 172px; top: 104px; width: 40px; height: 156px; background: linear-gradient(90deg, #5a1a24 0 3px, #7a2430 3px 37px, #5a1a24 37px)"></div>
    <div style="position: absolute; left: 152px; top: 2px; width: 80px; height: 104px; background: #0a0812; border-radius: 40px 40px 0 0; box-shadow: 0 0 0 4px #8a6a2a, 0 0 0 6px #3a2416"></div>
    <div class="spin" style="position: absolute; left: 160px; top: 14px; width: 64px; height: 64px; border-radius: 50%; background: conic-gradient(from 0deg, #7a4ad6, #4fd1e6, #1a1030, #b48cff, #4fd1e6, #7a4ad6); opacity: 0.85"></div>
    <div style="position: absolute; left: 160px; top: 14px; width: 64px; height: 64px; border-radius: 50%; background: radial-gradient(#e8f8ff 0, rgba(200,180,255,0.6) 18%, rgba(10,8,18,0) 62%)"></div>
    <div style="position: absolute; left: 156px; top: 84px; width: 72px; text-align: center; font-size: 9px; font-weight: 700; color: #c9b0ff; text-shadow: 1px 1px 0 #08070a">차원의 문</div>
    <div style="position: absolute; inset: 0; pointer-events: none; background: radial-gradient(circle at 192px 160px, rgba(140,120,255,0.18) 0, rgba(140,120,255,0.05) 90px, rgba(6,4,10,0) 150px, rgba(6,4,10,0.5) 260px)"></div>
    <div class="glow" style="position: absolute; left: 142px; top: 106px; width: 100px; height: 100px; border-radius: 50%; pointer-events: none; background: radial-gradient(rgba(150,200,255,0.4), rgba(150,200,255,0) 70%)"></div>
    <div style="position: absolute; left: 178px; top: 160px; width: 28px; height: 20px; background: #4a3020; border-top: 3px solid #8a6a2a; clip-path: polygon(10% 0, 90% 0, 70% 100%, 30% 100%)"></div>
    <div class="float" style="position: absolute; left: 182px; top: 140px; width: 20px; height: 20px; border-radius: 50%; background: radial-gradient(circle at 35% 35%, #ffffff, #8ad8ff 35%, #7a4ad6 80%); box-shadow: 0 0 14px #8ad8ff"></div>
    <svg class="float" style="position: absolute; left: 128px; top: 114px; animation-delay: 0s" width="20" height="16" viewBox="0 0 10 8" shape-rendering="crispEdges" aria-hidden="true"><rect x="0" y="1" width="4" height="6" fill="#7a2430"/><rect x="6" y="1" width="4" height="6" fill="#7a2430"/><rect x="1" y="2" width="3" height="4" fill="#f4ecd8"/><rect x="6" y="2" width="3" height="4" fill="#f4ecd8"/><rect x="4" y="2" width="2" height="5" fill="#3a2a10"/><rect x="2" y="3" width="2" height="1" fill="#8a7a6a"/><rect x="6" y="4" width="2" height="1" fill="#8a7a6a"/></svg>
    <svg class="float" style="position: absolute; left: 262px; top: 236px; animation-delay: .6s" width="20" height="16" viewBox="0 0 10 8" shape-rendering="crispEdges" aria-hidden="true"><rect x="0" y="1" width="4" height="6" fill="#2a4a8a"/><rect x="6" y="1" width="4" height="6" fill="#2a4a8a"/><rect x="1" y="2" width="3" height="4" fill="#f4ecd8"/><rect x="6" y="2" width="3" height="4" fill="#f4ecd8"/><rect x="4" y="2" width="2" height="5" fill="#3a2a10"/><rect x="2" y="3" width="2" height="1" fill="#8a7a6a"/><rect x="6" y="4" width="2" height="1" fill="#8a7a6a"/></svg>
    <svg class="float" style="position: absolute; left: 40px; top: 150px; animation-delay: 1.1s" width="20" height="16" viewBox="0 0 10 8" shape-rendering="crispEdges" aria-hidden="true"><rect x="0" y="1" width="4" height="6" fill="#2a6a3a"/><rect x="6" y="1" width="4" height="6" fill="#2a6a3a"/><rect x="1" y="2" width="3" height="4" fill="#f4ecd8"/><rect x="6" y="2" width="3" height="4" fill="#f4ecd8"/><rect x="4" y="2" width="2" height="5" fill="#3a2a10"/><rect x="2" y="3" width="2" height="1" fill="#8a7a6a"/><rect x="6" y="4" width="2" height="1" fill="#8a7a6a"/></svg>
    <svg class="float" style="position: absolute; left: 338px; top: 108px; animation-delay: .3s" width="20" height="16" viewBox="0 0 10 8" shape-rendering="crispEdges" aria-hidden="true"><rect x="0" y="1" width="4" height="6" fill="#6a3a8a"/><rect x="6" y="1" width="4" height="6" fill="#6a3a8a"/><rect x="1" y="2" width="3" height="4" fill="#f4ecd8"/><rect x="6" y="2" width="3" height="4" fill="#f4ecd8"/><rect x="4" y="2" width="2" height="5" fill="#3a2a10"/><rect x="2" y="3" width="2" height="1" fill="#8a7a6a"/><rect x="6" y="4" width="2" height="1" fill="#8a7a6a"/></svg>

    <div style="position: absolute; left: 16px; top: 112px; width: 40px; height: 30px; background: #5a3a20; border: 2px solid #3a2410; box-sizing: border-box; border-radius: 2px"><div style="margin: 4px; height: 3px; background: #e8dcc0"></div><div style="margin: 0 4px 3px; height: 3px; width: 18px; background: #e8dcc0"></div><div style="margin: 0 4px; height: 3px; background: #e8dcc0"></div></div>
    <div style="position: absolute; left: 10px; top: 144px; padding: 0 4px; background: rgba(8,7,10,0.8); border-radius: 3px; font-size: 9px; color: #c9c0d6">의뢰 게시판</div>

    <div style="position: absolute; left: 306px; top: 176px; width: 66px; height: 14px; background: repeating-linear-gradient(90deg, #3a2a5a 0 11px, #e8dcc0 11px 22px); border-radius: 2px"></div>
    <div style="position: absolute; left: 310px; top: 190px; width: 58px; height: 26px; background: #5a3a20; border-bottom: 3px solid #3a2410"></div>
    <svg class="bob" style="position: absolute; left: 324px; top: 152px; filter: hue-rotate(40deg)" width="30" height="30" viewBox="0 0 12 12" shape-rendering="crispEdges" role="img" aria-label="떠돌이 상인"><use href="#s-mage"/></svg>
    <div style="position: absolute; left: 308px; top: 220px; padding: 0 4px; background: rgba(8,7,10,0.8); border-radius: 3px; font-size: 9px; color: #f2c14e">떠돌이 상인</div>

    <div style="position: absolute; left: 62px; top: 76px; padding: 4px 8px; background: #f4ecd8; color: #1a1208; border-radius: 8px; font-size: 10px; font-weight: 700">어서 와요, 원정대!</div>
    <svg class="bob" style="position: absolute; left: 84px; top: 104px; filter: hue-rotate(200deg)" width="36" height="36" viewBox="0 0 12 12" shape-rendering="crispEdges" role="img" aria-label="사서 하늘곰"><use href="#s-hero"/></svg>
    <div style="position: absolute; left: 82px; top: 140px; padding: 0 4px; background: rgba(8,7,10,0.8); border-radius: 3px; font-size: 10px; font-weight: 700; color: #e8e2f0">사서 하늘곰</div>

    <svg class="walk" style="position: absolute; left: 280px; top: 92px; filter: hue-rotate(260deg)" width="36" height="36" viewBox="0 0 12 12" shape-rendering="crispEdges" role="img" aria-label="밤까마귀"><use href="#s-mage"/></svg>
    <div class="walk" style="position: absolute; left: 272px; top: 128px; padding: 0 4px; background: rgba(8,7,10,0.8); border-radius: 3px; font-size: 10px; font-weight: 700; color: #e8e2f0">밤까마귀</div>

    <svg style="position: absolute; left: 30px; top: 192px; filter: hue-rotate(90deg)" width="36" height="36" viewBox="0 0 12 12" shape-rendering="crispEdges" role="img" aria-label="루나"><use href="#s-ally"/></svg>
    <div style="position: absolute; left: 34px; top: 228px; padding: 0 4px; background: rgba(8,7,10,0.8); border-radius: 3px; font-size: 10px; font-weight: 700; color: #e8e2f0">루나</div>

    <svg style="position: absolute; left: 236px; top: 154px" width="36" height="36" viewBox="0 0 12 12" shape-rendering="crispEdges" role="img" aria-label="손님 세린"><use href="#s-ally"/></svg>
    <div style="position: absolute; left: 238px; top: 190px; padding: 0 4px; background: rgba(8,7,10,0.8); border-radius: 3px; font-size: 10px; font-weight: 700; color: #4fd1e6">세린</div>
    <svg class="bob" style="position: absolute; left: 196px; top: 190px" width="36" height="36" viewBox="0 0 12 12" shape-rendering="crispEdges" role="img" aria-label="손님 도윤"><use href="#s-mage"/></svg>
    <div style="position: absolute; left: 198px; top: 226px; padding: 0 4px; background: rgba(8,7,10,0.8); border-radius: 3px; font-size: 10px; font-weight: 700; color: #7ee06a">도윤</div>
    <svg style="position: absolute; left: 126px; top: 160px" width="36" height="36" viewBox="0 0 12 12" shape-rendering="crispEdges" role="img" aria-label="내 캐릭터 로완"><use href="#s-hero"/></svg>
    <div style="position: absolute; left: 126px; top: 196px; padding: 0 4px; background: rgba(8,7,10,0.8); border-radius: 3px; font-size: 10px; font-weight: 700; color: #ffd23f">로완</div>

    <div style="position: absolute; left: 8px; bottom: 8px; display: flex; align-items: center; gap: 6px; padding: 5px 10px; background: rgba(13,11,16,0.9); border: 1px solid #5a3a8a; border-radius: 14px; font-size: 11px; font-weight: 700; color: #c9b0ff">차원의 도서관</div>
  </div>
`;
