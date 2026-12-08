import { useEffect, useMemo, useRef } from "react";
import { Animated, Easing, useWindowDimensions, View } from "react-native";
import Svg, { Circle, Defs, Ellipse, LinearGradient, Path, RadialGradient, Rect, Stop } from "react-native-svg";
import { useTheme } from "../theme";
import { AppText } from "./AppText";

/**
 * A skin's decoration over the screen, never in the way of a tap (pointerEvents none, faint). All our own drawing:
 * dots, lines and simple shapes; no picture from any film, game or brand.
 *
 * 2026-12-08 (user: more of each skin's own life): 황혼의 재즈 also has shooting stars and a dusk glow on the
 * horizon; 8비트 모험 pixel sparkles and drifting pixel clouds; 설레는 마음 hearts of three tints and sizes with
 * glints and a pink glow; 첫눈 오는 날 near and far snow and a snow bank; new 슈퍼메카닉 (cockpit HUD) and
 * 신선놀음 (ink-wash mountains, mist, falling plum petals, a seal).
 */
export function SkinDecor() {
  const { skin } = useTheme();
  if (skin.decor === "stars") return <><DuskGlow /><Stars /><ShootingStar /></>;
  if (skin.decor === "hearts") return <><PinkGlow /><Drift kind="hearts" /><Glints /></>;
  if (skin.decor === "snow") return <><Drift kind="snowFar" /><Drift kind="snow" /><SnowBank /></>;
  if (skin.decor === "pixel") return <><PixelClouds /><PixelSparkles /></>;
  if (skin.decor === "mecha") return <Hud />;
  if (skin.decor === "ink") return <Ink />;
  return null;
}

const fill = { position: "absolute" as const, left: 0, right: 0, top: 0, bottom: 0 };
const seeded = (seed: number) => () => { seed = (seed * 9301 + 49297) % 233280; return seed / 233280; };

/** A native-driven loop over 0 → 1 for each value (with a pause before), stopped when the skin changes. */
function useLoops(values: Animated.Value[], ms: (i: number) => number, delay: (i: number) => number, back = false) {
  useEffect(() => {
    const loops = values.map((v, i) => Animated.loop(Animated.sequence([
      Animated.delay(delay(i)),
      Animated.timing(v, { toValue: 1, duration: ms(i), easing: back ? Easing.inOut(Easing.quad) : Easing.linear, useNativeDriver: true }),
      back
        ? Animated.timing(v, { toValue: 0, duration: ms(i), easing: Easing.inOut(Easing.quad), useNativeDriver: true })
        : Animated.timing(v, { toValue: 0, duration: 0, useNativeDriver: true }),
    ])));
    loops.forEach((l) => l.start());
    return () => loops.forEach((l) => l.stop());
  }, [values]); // eslint-disable-line react-hooks/exhaustive-deps
}

// ───────── 설레는 마음 · 첫눈 오는 날 ─────────
/**
 * Hearts rising slowly from the lower screen in three tints and sizes, turning a little; snowflakes falling from the
 * top, near ones bigger and quicker, far ones small and faint.
 */
function Drift({ kind }: { kind: "hearts" | "snow" | "snowFar" }) {
  const { c } = useTheme();
  const { height } = useWindowDimensions();
  const items = useMemo(() => {
    const rnd = seeded(kind === "hearts" ? 11 : kind === "snow" ? 29 : 53);
    const n = kind === "hearts" ? 12 : kind === "snow" ? 14 : 22;
    return Array.from({ length: n }, (_, i) => ({
      x: rnd() * 96,
      size: kind === "snowFar" ? 5 + rnd() * 4 : kind === "snow" ? 10 + rnd() * 9 : 8 + rnd() * 14,
      ms: (kind === "hearts" ? 9000 : kind === "snow" ? 9000 : 16000) + rnd() * 7000,
      delay: rnd() * 9000, sway: 6 + rnd() * 16, spin: (rnd() - 0.5) * 50,
      tint: i % 3,
    }));
  }, [kind]);
  const values = useRef(items.map(() => new Animated.Value(0))).current;
  useLoops(values, (i) => items[i].ms, (i) => items[i].delay);
  const tints = kind === "hearts" ? [c.accent, "#FF9DB8", "#FFFFFF"] : [c.grabber, c.grabber, "#FFFFFF"];
  return (
    <View pointerEvents="none" style={{ ...fill, overflow: "hidden" }}>
      {items.map((it, i) => {
        const v = values[i];
        const y = kind === "hearts"
          ? v.interpolate({ inputRange: [0, 1], outputRange: [height * 0.97, height * 0.3] })
          : v.interpolate({ inputRange: [0, 1], outputRange: [-30, height + 10] });
        const x = v.interpolate({ inputRange: [0, 0.25, 0.5, 0.75, 1], outputRange: [0, it.sway, 0, -it.sway, 0] });
        const top = kind === "hearts" ? [0, 0.55, 0.35, 0] : kind === "snow" ? [0, 0.8, 0.8, 0] : [0, 0.45, 0.45, 0];
        const opacity = v.interpolate({ inputRange: [0, 0.1, 0.8, 1], outputRange: top });
        const rotate = v.interpolate({ inputRange: [0, 1], outputRange: ["0deg", `${it.spin}deg`] });
        return (
          <Animated.Text key={i} style={{ position: "absolute", left: `${it.x}%`, top: 0, fontSize: it.size, color: tints[it.tint], opacity, transform: [{ translateY: y }, { translateX: x }, { rotate }] }}>
            {kind === "hearts" ? "♥" : "❄"}
          </Animated.Text>
        );
      })}
    </View>
  );
}

/** Tiny four-pointed glints that flash here and there (설레는 마음). */
function Glints() {
  const { c } = useTheme();
  const spots = useMemo(() => { const rnd = seeded(71); return Array.from({ length: 7 }, () => ({ x: 4 + rnd() * 90, y: 8 + rnd() * 80, s: 8 + rnd() * 7, d: rnd() * 5000 })); }, []);
  const values = useRef(spots.map(() => new Animated.Value(0))).current;
  useLoops(values, () => 900, (i) => 2500 + spots[i].d, true);
  return (
    <View pointerEvents="none" style={fill}>
      {spots.map((p, i) => (
        <Animated.View key={i} style={{ position: "absolute", left: `${p.x}%`, top: `${p.y}%`, opacity: values[i].interpolate({ inputRange: [0, 1], outputRange: [0, 0.8] }), transform: [{ scale: values[i] }] }}>
          <Svg width={p.s} height={p.s} viewBox="0 0 10 10"><Path d="M5 0 L6 4 L10 5 L6 6 L5 10 L4 6 L0 5 L4 4 Z" fill={i % 2 ? "#FFFFFF" : c.accent} /></Svg>
        </Animated.View>
      ))}
    </View>
  );
}

/** A soft pink light rising from the bottom (설레는 마음). */
function PinkGlow() {
  const { c } = useTheme();
  return (
    <View pointerEvents="none" style={fill}>
      <Svg width="100%" height="100%" preserveAspectRatio="none" viewBox="0 0 100 100">
        <Defs><LinearGradient id="pg" x1="0" y1="1" x2="0" y2="0"><Stop offset="0" stopColor={c.accent} stopOpacity={0.14} /><Stop offset="0.35" stopColor={c.accent} stopOpacity={0} /></LinearGradient></Defs>
        <Rect x="0" y="0" width="100" height="100" fill="url(#pg)" />
      </Svg>
    </View>
  );
}

/** Snow resting along the bottom edge, in two soft banks (첫눈 오는 날). */
function SnowBank() {
  return (
    <View pointerEvents="none" style={{ position: "absolute", left: 0, right: 0, bottom: 0, height: 34 }}>
      <Svg width="100%" height="100%" preserveAspectRatio="none" viewBox="0 0 100 30">
        <Path d="M0 18 C12 12 22 16 34 13 C48 9 58 15 70 12 C82 9 92 14 100 11 L100 30 L0 30 Z" fill="#FFFFFF" opacity={0.4} />
        <Path d="M0 23 C14 19 26 22 40 19 C55 16 66 21 80 18 C90 16 96 19 100 18 L100 30 L0 30 Z" fill="#FFFFFF" opacity={0.6} />
      </Svg>
    </View>
  );
}

// ───────── 황혼의 재즈 ─────────
/** Small stars over the top of the screen that twinkle in three slow groups, as an evening sky over the city. */
function Stars() {
  const { c } = useTheme();
  const phases = useRef([0, 1, 2].map(() => new Animated.Value(0))).current;
  useLoops(phases, () => 1600, (i) => i * 900, true);
  const stars = useMemo(() => {
    const rnd = seeded(7);
    return Array.from({ length: 40 }, (_, i) => ({ x: rnd() * 100, y: Math.pow(rnd(), 1.6) * 32, r: rnd() < 0.15 ? 2.2 : 1.3, g: i % 3 }));
  }, []);
  return (
    <View pointerEvents="none" style={fill}>
      {stars.map((s, i) => (
        <Animated.View key={i} style={{
          position: "absolute", left: `${s.x}%`, top: `${s.y}%`, width: s.r * 2, height: s.r * 2, borderRadius: s.r, backgroundColor: i % 5 === 0 ? c.accent : c.text,
          opacity: phases[s.g].interpolate({ inputRange: [0, 1], outputRange: [0.15, 0.75] }),
        }} />
      ))}
    </View>
  );
}

/** Now and then a star falls across the upper sky, a short bright streak fading out. */
function ShootingStar() {
  const { c } = useTheme();
  const { width, height } = useWindowDimensions();
  const v = useRef(new Animated.Value(0)).current;
  useEffect(() => {
    const loop = Animated.loop(Animated.sequence([
      Animated.delay(6500),
      Animated.timing(v, { toValue: 1, duration: 900, easing: Easing.out(Easing.quad), useNativeDriver: true }),
      Animated.timing(v, { toValue: 0, duration: 0, useNativeDriver: true }),
    ]));
    loop.start();
    return () => loop.stop();
  }, [v]);
  const x = v.interpolate({ inputRange: [0, 1], outputRange: [width * 0.85, width * 0.35] });
  const y = v.interpolate({ inputRange: [0, 1], outputRange: [height * 0.04, height * 0.2] });
  const opacity = v.interpolate({ inputRange: [0, 0.15, 0.7, 1], outputRange: [0, 0.95, 0.6, 0] });
  return (
    <Animated.View pointerEvents="none" style={{ position: "absolute", left: 0, top: 0, opacity, transform: [{ translateX: x }, { translateY: y }, { rotate: "-28deg" }] }}>
      <Svg width={70} height={4} viewBox="0 0 70 4">
        <Defs><LinearGradient id="ss" x1="0" y1="0" x2="1" y2="0"><Stop offset="0" stopColor={c.text} stopOpacity={1} /><Stop offset="1" stopColor={c.accent} stopOpacity={0} /></LinearGradient></Defs>
        <Rect x="0" y="1" width="70" height="2" rx="1" fill="url(#ss)" />
      </Svg>
    </Animated.View>
  );
}

/** The last light of the day along the bottom of the sky: pink fading into the violet. */
function DuskGlow() {
  return (
    <View pointerEvents="none" style={fill}>
      <Svg width="100%" height="100%" preserveAspectRatio="none" viewBox="0 0 100 100">
        <Defs><LinearGradient id="dg" x1="0" y1="1" x2="0" y2="0"><Stop offset="0" stopColor="#FF8FA8" stopOpacity={0.16} /><Stop offset="0.12" stopColor="#F5C542" stopOpacity={0.06} /><Stop offset="0.3" stopColor="#F5C542" stopOpacity={0} /></LinearGradient></Defs>
        <Rect x="0" y="0" width="100" height="100" fill="url(#dg)" />
      </Svg>
    </View>
  );
}

// ───────── 8비트 모험 ─────────
/** Plus-shaped pixel sparkles that blink on and off in steps, like an old game's twinkle. */
function PixelSparkles() {
  const { c } = useTheme();
  const spots = useMemo(() => { const rnd = seeded(13); return Array.from({ length: 8 }, () => ({ x: 4 + rnd() * 90, y: 6 + rnd() * 70, d: rnd() * 4000, k: rnd() < 0.5 })); }, []);
  const values = useRef(spots.map(() => new Animated.Value(0))).current;
  useLoops(values, () => 700, (i) => 1800 + spots[i].d, true);
  return (
    <View pointerEvents="none" style={fill}>
      {spots.map((p, i) => {
        // stepped, not smooth: 0, half, full
        const opacity = values[i].interpolate({ inputRange: [0, 0.33, 0.34, 0.66, 0.67, 1], outputRange: [0, 0, 0.5, 0.5, 0.9, 0.9] });
        const col = p.k ? c.accent : c.info;
        return (
          <Animated.View key={i} style={{ position: "absolute", left: `${p.x}%`, top: `${p.y}%`, opacity }}>
            <Svg width={12} height={12} viewBox="0 0 3 3"><Rect x="1" y="0" width="1" height="3" fill={col} /><Rect x="0" y="1" width="3" height="1" fill={col} /></Svg>
          </Animated.View>
        );
      })}
    </View>
  );
}

/** Blocky pixel clouds drifting slowly across the top. */
function PixelClouds() {
  const { c } = useTheme();
  const { width } = useWindowDimensions();
  const clouds = [{ y: 6, s: 5, ms: 60000, d: 0 }, { y: 16, s: 4, ms: 80000, d: 20000 }];
  const values = useRef(clouds.map(() => new Animated.Value(0))).current;
  useLoops(values, (i) => clouds[i].ms, (i) => clouds[i].d);
  return (
    <View pointerEvents="none" style={{ ...fill, overflow: "hidden" }}>
      {clouds.map((cl, i) => (
        <Animated.View key={i} style={{ position: "absolute", top: `${cl.y}%`, left: 0, opacity: 0.35, transform: [{ translateX: values[i].interpolate({ inputRange: [0, 1], outputRange: [-cl.s * 14, width + 20] }) }] }}>
          <Svg width={cl.s * 14} height={cl.s * 6} viewBox="0 0 14 6">
            <Rect x="3" y="0" width="5" height="1" fill={c.surface} /><Rect x="2" y="1" width="9" height="1" fill={c.surface} /><Rect x="0" y="2" width="14" height="3" fill={c.surface} /><Rect x="1" y="5" width="12" height="1" fill={c.surface} />
            <Rect x="0" y="5" width="14" height="1" fill={c.text} opacity={0.25} />
          </Svg>
        </Animated.View>
      ))}
    </View>
  );
}

// ───────── 슈퍼메카닉 ─────────
/**
 * A cockpit HUD: corner brackets on the screen, a faint grid at the top, a scan line sweeping down now and then,
 * and two status lights blinking (orange and cyan).
 */
function Hud() {
  const { c } = useTheme();
  const { height } = useWindowDimensions();
  const scan = useRef(new Animated.Value(0)).current;
  const lights = useRef([new Animated.Value(0), new Animated.Value(0)]).current;
  useEffect(() => {
    const s = Animated.loop(Animated.sequence([
      Animated.timing(scan, { toValue: 1, duration: 3200, easing: Easing.inOut(Easing.quad), useNativeDriver: true }),
      Animated.timing(scan, { toValue: 0, duration: 0, useNativeDriver: true }),
      Animated.delay(4200),
    ]));
    s.start();
    return () => s.stop();
  }, [scan]);
  useLoops(lights, (i) => (i ? 700 : 1100), (i) => i * 500, true);
  const bracket = (pos: object, rot: string) => (
    <View style={{ position: "absolute", ...pos, transform: [{ rotate: rot }] }}>
      <Svg width={26} height={26} viewBox="0 0 26 26"><Path d="M1 25 L1 1 L25 1" stroke={c.info} strokeWidth={1.5} fill="none" opacity={0.5} /><Rect x="0" y="0" width="4" height="4" fill={c.accent} opacity={0.7} /></Svg>
    </View>
  );
  return (
    <View pointerEvents="none" style={fill}>
      {/* a faint grid over the top, fading downwards */}
      <Svg width="100%" height="28%" preserveAspectRatio="none" viewBox="0 0 100 28" style={{ position: "absolute", top: 0 }}>
        <Defs><LinearGradient id="gf" x1="0" y1="0" x2="0" y2="1"><Stop offset="0" stopColor={c.info} stopOpacity={0.1} /><Stop offset="1" stopColor={c.info} stopOpacity={0} /></LinearGradient></Defs>
        {Array.from({ length: 11 }, (_, i) => <Rect key={`v${i}`} x={i * 10} y="0" width="0.15" height="28" fill="url(#gf)" />)}
        {Array.from({ length: 6 }, (_, i) => <Rect key={`h${i}`} x="0" y={i * 5} width="100" height="0.12" fill={c.info} opacity={0.08 - i * 0.012} />)}
      </Svg>
      {bracket({ left: 6, top: 44 }, "0deg")}
      {bracket({ right: 6, top: 44 }, "90deg")}
      {bracket({ left: 6, bottom: 90 }, "-90deg")}
      {bracket({ right: 6, bottom: 90 }, "180deg")}
      {/* the scan line */}
      <Animated.View style={{ position: "absolute", left: 0, right: 0, top: 0, height: 40, opacity: scan.interpolate({ inputRange: [0, 0.05, 0.9, 1], outputRange: [0, 1, 1, 0] }),
        transform: [{ translateY: scan.interpolate({ inputRange: [0, 1], outputRange: [-40, height] }) }] }}>
        <Svg width="100%" height="40" preserveAspectRatio="none" viewBox="0 0 100 40">
          <Defs><LinearGradient id="sc" x1="0" y1="0" x2="0" y2="1"><Stop offset="0" stopColor={c.info} stopOpacity={0} /><Stop offset="0.9" stopColor={c.info} stopOpacity={0.1} /><Stop offset="1" stopColor={c.info} stopOpacity={0.45} /></LinearGradient></Defs>
          <Rect x="0" y="0" width="100" height="40" fill="url(#sc)" />
        </Svg>
      </Animated.View>
      {/* status lights */}
      <View style={{ position: "absolute", right: 40, top: 50, flexDirection: "row", gap: 6 }}>
        {lights.map((v, i) => <Animated.View key={i} style={{ width: 5, height: 5, borderRadius: 1, backgroundColor: i ? c.info : c.accent, opacity: v.interpolate({ inputRange: [0, 1], outputRange: [0.2, 0.9] }) }} />)}
      </View>
    </View>
  );
}

// ───────── 신선놀음 ─────────
/**
 * An ink-wash landscape: layered far mountains in pale ink along the bottom, a band of mist drifting across, plum
 * petals falling slowly, a small round sun in pale cinnabar, and a red seal (仙) in the lower corner.
 */
function Ink() {
  const { c } = useTheme();
  const { width, height } = useWindowDimensions();
  const mist = useRef(new Animated.Value(0)).current;
  useLoops([mist], () => 26000, () => 0, true);
  const petals = useMemo(() => { const rnd = seeded(41); return Array.from({ length: 9 }, () => ({ x: rnd() * 95, ms: 14000 + rnd() * 9000, d: rnd() * 12000, s: 6 + rnd() * 5, sway: 10 + rnd() * 22, spin: 90 + rnd() * 200 })); }, []);
  const pv = useRef(petals.map(() => new Animated.Value(0))).current;
  useLoops(pv, (i) => petals[i].ms, (i) => petals[i].d);
  const ink = c.text;
  return (
    <View pointerEvents="none" style={{ ...fill, overflow: "hidden" }}>
      {/* sun, low and pale */}
      <Svg width={70} height={70} style={{ position: "absolute", right: 28, top: 70 }}>
        <Defs><RadialGradient id="sun" cx="50%" cy="50%" r="50%"><Stop offset="0" stopColor={c.accent} stopOpacity={0.22} /><Stop offset="0.7" stopColor={c.accent} stopOpacity={0.12} /><Stop offset="1" stopColor={c.accent} stopOpacity={0} /></RadialGradient></Defs>
        <Circle cx="35" cy="35" r="35" fill="url(#sun)" />
      </Svg>
      {/* mountains: three layers of ink, far ones paler */}
      <Svg width="100%" height={180} preserveAspectRatio="none" viewBox="0 0 100 60" style={{ position: "absolute", left: 0, right: 0, bottom: 0 }}>
        <Path d="M0 34 C6 26 10 18 16 22 C20 25 22 14 28 10 C33 7 36 20 42 21 C48 22 52 12 58 15 C64 18 66 26 72 22 C78 18 82 8 88 12 C93 15 96 24 100 22 L100 60 L0 60 Z" fill={ink} opacity={0.05} />
        <Path d="M0 42 C8 36 12 30 20 33 C26 35 30 26 36 25 C42 24 46 34 54 32 C60 30 64 22 70 26 C76 30 82 36 90 31 C95 28 98 30 100 31 L100 60 L0 60 Z" fill={ink} opacity={0.08} />
        <Path d="M0 50 C10 45 18 47 26 43 C34 39 40 46 50 45 C60 44 66 40 74 43 C84 47 92 44 100 46 L100 60 L0 60 Z" fill={ink} opacity={0.12} />
      </Svg>
      {/* a band of mist drifting slowly across */}
      <Animated.View style={{ position: "absolute", left: -width * 0.3, bottom: 110, opacity: 0.55,
        transform: [{ translateX: mist.interpolate({ inputRange: [0, 1], outputRange: [0, width * 0.6] }) }] }}>
        <Svg width={width * 1.1} height={60} viewBox="0 0 110 60">
          <Defs><RadialGradient id="mi" cx="50%" cy="50%" rx="50%" ry="50%"><Stop offset="0" stopColor={c.bg} stopOpacity={0.95} /><Stop offset="1" stopColor={c.bg} stopOpacity={0} /></RadialGradient></Defs>
          <Ellipse cx="55" cy="30" rx="55" ry="18" fill="url(#mi)" />
        </Svg>
      </Animated.View>
      {/* plum petals falling */}
      {petals.map((p, i) => (
        <Animated.View key={i} style={{ position: "absolute", left: `${p.x}%`, top: 0,
          opacity: pv[i].interpolate({ inputRange: [0, 0.1, 0.85, 1], outputRange: [0, 0.7, 0.55, 0] }),
          transform: [
            { translateY: pv[i].interpolate({ inputRange: [0, 1], outputRange: [-20, height * 0.9] }) },
            { translateX: pv[i].interpolate({ inputRange: [0, 0.3, 0.6, 1], outputRange: [0, p.sway, -p.sway * 0.5, p.sway * 0.3] }) },
            { rotate: pv[i].interpolate({ inputRange: [0, 1], outputRange: ["0deg", `${p.spin}deg`] }) },
          ] }}>
          <Svg width={p.s} height={p.s} viewBox="0 0 10 10"><Path d="M5 0 C8 2 9 6 5 10 C1 6 2 2 5 0 Z" fill={i % 3 ? "#E7A3A8" : c.accent} /></Svg>
        </Animated.View>
      ))}
      {/* the seal */}
      <View style={{ position: "absolute", right: 14, bottom: 96, width: 24, height: 24, borderRadius: 3, borderWidth: 1.5, borderColor: c.accent, alignItems: "center", justifyContent: "center", opacity: 0.55, transform: [{ rotate: "-4deg" }] }}>
        <AppText raw={c.accent} style={{ fontSize: 13, lineHeight: 16, fontWeight: "700" }}>仙</AppText>
      </View>
    </View>
  );
}

/** 8비트 모험: a black pixel frame for cards and bars; 슈퍼메카닉: a thin steel edge; nothing for the others. */
export function useFrame(): { borderWidth?: number; borderColor?: string } {
  const { c, skin } = useTheme();
  return skin.square ? { borderWidth: 2, borderColor: c.text } : skin.frame ? { borderWidth: skin.frame.width, borderColor: skin.frame.color } : {};
}
/** A corner radius as the skin draws it (square for 8비트 모험, machined for 슈퍼메카닉). */
export function useRadius() {
  const { skin } = useTheme();
  return (r: number) => (skin.square ? Math.min(r, 3) : skin.radiusMax ? Math.min(r, skin.radiusMax) : r);
}
