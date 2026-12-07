// Browser AI Pose Detection (MediaPipe PoseLandmarker + Contour Fallback)
// + 3D Articulated Cloth Mesh Overlay:
//   - Half-Sleeve Length Clamping (40%-45% upper arm) & Armpit Pivot Constraint (>60 deg)
//   - Subdivided Quadratic Bezier Curved Sleeves & 2-Segment Elbow Bending
//   - Lower-Body Two-Segment Pants Mesh (Hips 23/24, Knees 25/26, Ankles 27/28 + Frame Fade)
//   - Full-Body Ladies Dresses Mesh (Bodice + Curved Flared Skirt)
// + Interactive 3D Front/Back Garment Mesh Viewer with Width/Depth Tuning

const MEDIAPIPE_BUNDLE_URL = "https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision/vision_bundle.mjs";
const MEDIAPIPE_WASM_URL = "https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision/wasm";
const MEDIAPIPE_MODEL_URL = "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/1/pose_landmarker_lite.task";

export class BrowserPoseEngine {
  constructor() {
    this.imageLandmarker = null;
    this.videoLandmarker = null;
    this.ready = false;
    this.loading = false;
    this.statusText = "Initializing MediaPipe Pose AI...";
    this.lastLoadError = null;
  }

  async init(onStatus) {
    if (this.ready || this.loading) return this.ready;
    this.loading = true;
    try {
      const visionMod = await import(MEDIAPIPE_BUNDLE_URL);
      const { FilesetResolver, PoseLandmarker } = visionMod;
      const vision = await FilesetResolver.forVisionTasks(MEDIAPIPE_WASM_URL);

      const createWithDelegate = async (runningMode, delegate) => {
        return await PoseLandmarker.createFromOptions(vision, {
          baseOptions: {
            modelAssetPath: MEDIAPIPE_MODEL_URL,
            delegate
          },
          runningMode,
          numPoses: 1,
          minPoseDetectionConfidence: 0.4,
          minPosePresenceConfidence: 0.4,
          minTrackingConfidence: 0.4
        });
      };

      try {
        this.imageLandmarker = await createWithDelegate("IMAGE", "GPU");
        this.videoLandmarker = await createWithDelegate("VIDEO", "GPU");
        this.statusText = "MediaPipe 3D Pose Ready (GPU)";
      } catch {
        this.imageLandmarker = await createWithDelegate("IMAGE", "CPU");
        this.videoLandmarker = await createWithDelegate("VIDEO", "CPU");
        this.statusText = "MediaPipe 3D Pose Ready (CPU)";
      }
      this.ready = true;
    } catch (err) {
      this.lastLoadError = err?.message || "CDN unavailable";
      this.statusText = "Contour Vision Fallback Active (" + this.lastLoadError + ")";
    } finally {
      this.loading = false;
      if (onStatus) onStatus(this.statusText, this.ready);
    }
    return this.ready;
  }

  detectImage(canvasOrImg, width, height) {
    if (this.ready && this.imageLandmarker) {
      try {
        const res = this.imageLandmarker.detect(canvasOrImg);
        const lms = res?.landmarks?.[0];
        const parsed = this.extractFromMediaPipe(lms, width, height);
        if (parsed) return parsed;
      } catch {
        // Fallback below.
      }
    }
    return this.detectContourFallback(canvasOrImg, width, height);
  }

  detectVideo(videoEl, timestampMs, width, height) {
    if (this.ready && this.videoLandmarker) {
      try {
        const res = this.videoLandmarker.detectForVideo(videoEl, timestampMs);
        const lms = res?.landmarks?.[0];
        const parsed = this.extractFromMediaPipe(lms, width, height);
        if (parsed) return parsed;
      } catch {
        // Fallback below.
      }
    }
    return this.detectContourFallback(videoEl, width, height);
  }

  extractFromMediaPipe(lms, width, height) {
    if (!lms || lms.length < 25) return null;
    const pt = (idx, clampY = true) => {
      const m = lms[idx];
      if (!m) return null;
      const vis = m.visibility ?? m.presence ?? 0.9;
      const inFrame = m.x >= -0.02 && m.x <= 1.02 && m.y >= -0.02 && m.y <= 0.99;
      return {
        x: Math.max(0, Math.min(width - 1, m.x * width)),
        y: clampY ? Math.max(0, Math.min(height - 1, m.y * height)) : m.y * height,
        z: m.z || 0,
        inFrame,
        confidence: vis
      };
    };

    const nose = pt(0);
    const leftEye = pt(2);
    const rightEye = pt(5);
    const leftEar = pt(7);
    const rightEar = pt(8);
    const leftShoulder = pt(11);
    const rightShoulder = pt(12);
    const leftElbow = pt(13);
    const rightElbow = pt(14);
    const leftWrist = pt(15);
    const rightWrist = pt(16);
    const leftHand = pt(19) || leftWrist;
    const rightHand = pt(20) || rightWrist;
    let leftHip = pt(23);
    let rightHip = pt(24);
    let leftKnee = lms.length > 25 ? pt(25, false) : null;
    let rightKnee = lms.length > 26 ? pt(26, false) : null;
    let leftAnkle = lms.length > 27 ? pt(27, false) : null;
    let rightAnkle = lms.length > 28 ? pt(28, false) : null;

    if (!leftShoulder || !rightShoulder || leftShoulder.confidence < 0.22 || rightShoulder.confidence < 0.22) {
      return null;
    }
    const shWidth = Math.hypot(leftShoulder.x - rightShoulder.x, leftShoulder.y - rightShoulder.y);
    if (shWidth < width * 0.08) return null;

    const sMidX = (leftShoulder.x + rightShoulder.x) / 2;
    const sMidY = (leftShoulder.y + rightShoulder.y) / 2;

    let hipsEstimated = false;
    if (!leftHip || !rightHip || leftHip.confidence < 0.22 || rightHip.confidence < 0.22) {
      hipsEstimated = true;
      const estTorso = Math.max(shWidth * 0.95, Math.min(height - sMidY - 8, shWidth * 1.42));
      const hipY = Math.min(height - 4, sMidY + estTorso);
      const halfHip = shWidth * 0.42;
      const lSign = leftShoulder.x >= rightShoulder.x ? 1 : -1;
      leftHip = { x: sMidX + lSign * halfHip, y: hipY, z: 0, inFrame: hipY < height * 0.98, confidence: 0.55 };
      rightHip = { x: sMidX - lSign * halfHip, y: hipY, z: 0, inFrame: hipY < height * 0.98, confidence: 0.55 };
    }

    const hipMidX = (leftHip.x + rightHip.x) / 2;
    const hipMidY = (leftHip.y + rightHip.y) / 2;
    const hipW = Math.max(20, Math.hypot(leftHip.x - rightHip.x, leftHip.y - rightHip.y));
    const torsoH = Math.max(30, Math.hypot(sMidX - hipMidX, sMidY - hipMidY));
    const lHipSign = leftHip.x >= rightHip.x ? 1 : -1;

    const kneesVisible = Boolean(
      leftKnee && rightKnee &&
      leftKnee.confidence >= 0.22 && rightKnee.confidence >= 0.22 &&
      leftKnee.inFrame && rightKnee.inFrame
    );
    if (!kneesVisible) {
      const estKneeY = hipMidY + Math.max(torsoH * 0.84, hipW * 1.40);
      leftKnee = { x: leftHip.x + lHipSign * hipW * 0.04, y: estKneeY, z: 0, inFrame: estKneeY < height * 0.98, confidence: 0.35 };
      rightKnee = { x: rightHip.x - lHipSign * hipW * 0.04, y: estKneeY, z: 0, inFrame: estKneeY < height * 0.98, confidence: 0.35 };
    }

    const anklesVisible = Boolean(
      leftAnkle && rightAnkle &&
      leftAnkle.confidence >= 0.22 && rightAnkle.confidence >= 0.22 &&
      leftAnkle.inFrame && rightAnkle.inFrame
    );
    if (!anklesVisible) {
      const thighVecL = { x: leftKnee.x - leftHip.x, y: Math.max(18, leftKnee.y - leftHip.y) };
      const thighVecR = { x: rightKnee.x - rightHip.x, y: Math.max(18, rightKnee.y - rightHip.y) };
      leftAnkle = {
        x: leftKnee.x + thighVecL.x * 0.86,
        y: leftKnee.y + Math.max(torsoH * 0.82, thighVecL.y * 0.92),
        z: 0,
        inFrame: false,
        confidence: 0.25
      };
      rightAnkle = {
        x: rightKnee.x + thighVecR.x * 0.86,
        y: rightKnee.y + Math.max(torsoH * 0.82, thighVecR.y * 0.92),
        z: 0,
        inFrame: false,
        confidence: 0.25
      };
    }

    const neckPosition = nose && nose.confidence >= 0.22
      ? {
          x: sMidX + 0.18 * (nose.x - sMidX),
          y: Math.max(0, sMidY - Math.max(shWidth * 0.14, Math.min(shWidth * 0.25, (sMidY - nose.y) * 0.24))),
          confidence: Math.min(1, (leftShoulder.confidence + rightShoulder.confidence + nose.confidence) / 3)
        }
      : {
          x: sMidX,
          y: Math.max(0, sMidY - shWidth * 0.16),
          confidence: (leftShoulder.confidence + rightShoulder.confidence) / 2
        };

    const noseConf = nose ? nose.confidence : 0;
    const eyeConf = Math.max(leftEye?.confidence || 0, rightEye?.confidence || 0);
    const backFacing = noseConf < 0.25 && eyeConf < 0.25 && leftShoulder.confidence >= 0.35 && rightShoulder.confidence >= 0.35;

    return buildPoseMetrics({
      nose, leftEar, rightEar, leftShoulder, rightShoulder,
      leftElbow, rightElbow, leftWrist, rightWrist, leftHand, rightHand,
      leftHip, rightHip, leftKnee, rightKnee, leftAnkle, rightAnkle,
      kneesVisible, anklesVisible, neckPosition,
      width, height, hipsEstimated, backFacing,
      detectionMethod: "MediaPipe BlazePose 3D AI"
    });
  }

  detectContourFallback(sourceEl, width, height) {
    const sw = 120;
    const sh = Math.max(90, Math.round((height / Math.max(1, width)) * sw));
    const tmp = document.createElement("canvas");
    tmp.width = sw;
    tmp.height = sh;
    const ctx = tmp.getContext("2d", { willReadFrequently: true });
    ctx.drawImage(sourceEl, 0, 0, sw, sh);
    const data = ctx.getImageData(0, 0, sw, sh).data;

    let bgR = 0, bgG = 0, bgB = 0;
    const corners = [0, (sw - 1) * 4, ((sh - 1) * sw) * 4, (sw * sh - 1) * 4];
    for (const c of corners) {
      bgR += data[c]; bgG += data[c + 1]; bgB += data[c + 2];
    }
    bgR /= 4; bgG /= 4; bgB /= 4;

    let minX = sw, maxX = 0, minY = sh, maxY = 0;
    let fgCount = 0;
    for (let y = 2; y < sh - 2; y++) {
      for (let x = 2; x < sw - 2; x++) {
        const i = (y * sw + x) * 4;
        const diff = Math.abs(data[i] - bgR) + Math.abs(data[i + 1] - bgG) + Math.abs(data[i + 2] - bgB);
        if (diff > 55) {
          fgCount++;
          if (x < minX) minX = x;
          if (x > maxX) maxX = x;
          if (y < minY) minY = y;
          if (y > maxY) maxY = y;
        }
      }
    }

    if (fgCount < sw * sh * 0.04 || (maxX - minX) < sw * 0.16) {
      minX = sw * 0.25; maxX = sw * 0.75;
      minY = sh * 0.10; maxY = sh * 0.90;
    }

    const sx = width / sw;
    const sy = height / sh;
    const boxX1 = minX * sx;
    const boxX2 = maxX * sx;
    const boxY1 = minY * sy;
    const boxY2 = maxY * sy;
    const boxW = Math.max(width * 0.22, boxX2 - boxX1);
    const boxH = Math.max(height * 0.30, boxY2 - boxY1);

    const cx = (boxX1 + boxX2) / 2;
    const halfSh = Math.min(width * 0.36, boxW * 0.42);
    const shoulderY = boxY1 + boxH * 0.29;
    const neckY = boxY1 + boxH * 0.23;
    const noseY = boxY1 + boxH * 0.12;
    const torsoH = halfSh * 2 * 1.28;
    const hipY = Math.min(height - 6, shoulderY + torsoH);
    const halfHip = halfSh * 0.84;
    const kneeY = hipY + torsoH * 0.85;
    const ankleY = kneeY + torsoH * 0.82;

    return buildPoseMetrics({
      nose: { x: cx, y: noseY, z: 0, confidence: 0.62 },
      leftEar: null, rightEar: null,
      leftShoulder: { x: cx + halfSh, y: shoulderY, z: 0, confidence: 0.65 },
      rightShoulder: { x: cx - halfSh, y: shoulderY, z: 0, confidence: 0.65 },
      leftElbow: null, rightElbow: null, leftWrist: null, rightWrist: null,
      leftHand: null, rightHand: null,
      leftHip: { x: cx + halfHip, y: hipY, z: 0, inFrame: hipY < height * 0.98, confidence: 0.55 },
      rightHip: { x: cx - halfHip, y: hipY, z: 0, inFrame: hipY < height * 0.98, confidence: 0.55 },
      leftKnee: { x: cx + halfHip * 0.92, y: kneeY, z: 0, inFrame: kneeY < height * 0.98, confidence: 0.30 },
      rightKnee: { x: cx - halfHip * 0.92, y: kneeY, z: 0, inFrame: kneeY < height * 0.98, confidence: 0.30 },
      leftAnkle: { x: cx + halfHip * 0.88, y: ankleY, z: 0, inFrame: ankleY < height * 0.98, confidence: 0.20 },
      rightAnkle: { x: cx - halfHip * 0.88, y: ankleY, z: 0, inFrame: ankleY < height * 0.98, confidence: 0.20 },
      kneesVisible: kneeY < height * 0.96,
      anklesVisible: ankleY < height * 0.96,
      neckPosition: { x: cx, y: neckY, z: 0, confidence: 0.66 },
      width, height, hipsEstimated: true, backFacing: false,
      detectionMethod: "Browser Contour Vision Fallback"
    });
  }
}

function buildPoseMetrics(p) {
  const shWidth = Math.max(20, Math.hypot(p.leftShoulder.x - p.rightShoulder.x, p.leftShoulder.y - p.rightShoulder.y));
  const hipWidth = Math.max(18, Math.hypot(p.leftHip.x - p.rightHip.x, p.leftHip.y - p.rightHip.y));
  const sMid = { x: (p.leftShoulder.x + p.rightShoulder.x) / 2, y: (p.leftShoulder.y + p.rightShoulder.y) / 2 };
  const hMid = { x: (p.leftHip.x + p.rightHip.x) / 2, y: (p.leftHip.y + p.rightHip.y) / 2 };
  const kMid = p.leftKnee && p.rightKnee
    ? { x: (p.leftKnee.x + p.rightKnee.x) / 2, y: (p.leftKnee.y + p.rightKnee.y) / 2 }
    : { x: hMid.x, y: hMid.y + shWidth * 1.15 };
  const aMid = p.leftAnkle && p.rightAnkle
    ? { x: (p.leftAnkle.x + p.rightAnkle.x) / 2, y: (p.leftAnkle.y + p.rightAnkle.y) / 2 }
    : { x: kMid.x, y: kMid.y + shWidth * 1.10 };
  const torsoHeight = Math.max(30, Math.hypot(sMid.x - hMid.x, sMid.y - hMid.y));

  const imgLeft = p.rightShoulder.x <= p.leftShoulder.x ? p.rightShoulder : p.leftShoulder;
  const imgRight = p.rightShoulder.x <= p.leftShoulder.x ? p.leftShoulder : p.rightShoulder;
  const rawAngle = (Math.atan2(imgRight.y - imgLeft.y, imgRight.x - imgLeft.x) * 180) / Math.PI;
  const shoulderAngleDeg = Math.max(-35, Math.min(35, rawAngle));

  const halfSh = Math.max(12, shWidth * 0.5);
  const noseOffset = p.nose && p.nose.confidence >= 0.2 ? (p.nose.x - sMid.x) / halfSh : 0;
  let earBias = 0;
  if (p.leftEar && p.rightEar) {
    if (p.leftEar.confidence >= 0.25 && p.rightEar.confidence < 0.2) earBias = -0.25;
    else if (p.rightEar.confidence >= 0.25 && p.leftEar.confidence < 0.2) earBias = 0.25;
  }
  const shoulderZDiff = (p.leftShoulder.z || 0) - (p.rightShoulder.z || 0);
  const hipZDiff = ((p.leftHip && p.leftHip.z) || 0) - ((p.rightHip && p.rightHip.z) || 0);
  const zDiffBias = shoulderZDiff * 0.65 + hipZDiff * 0.35;
  const yawNorm = Math.max(-1, Math.min(1, noseOffset * 1.15 + earBias + zDiffBias));
  const bodyYawDeg = yawNorm * 38;
  const hipYawNorm = Math.max(-1, Math.min(1, yawNorm * 0.56 + hipZDiff * 0.88));
  const hipYawDeg = hipYawNorm * 38;

  const neckRatio = Math.abs(sMid.y - p.neckPosition.y) / Math.max(20, shWidth);
  const bodyPitchDeg = Math.max(-18, Math.min(18, (0.18 - neckRatio) * 75));

  const ratio = shWidth / Math.max(1, torsoHeight);
  const estimatedBodyBuild = ratio >= 0.80 ? "Broad / Athletic" : ratio >= 0.66 ? "Balanced / Regular" : "Slim / Tailored";
  const relSh = shWidth / Math.max(1, p.width);
  const recommendedSize = relSh < 0.23 ? "S" : relSh < 0.31 ? "M" : relSh < 0.39 ? "L" : "XL";

  const overallConfidence = (p.leftShoulder.confidence + p.rightShoulder.confidence +
    p.leftHip.confidence + p.rightHip.confidence + p.neckPosition.confidence) / 5;

  return {
    ...p,
    shoulderMid: sMid,
    hipMid: hMid,
    kneeMid: kMid,
    ankleMid: aMid,
    shoulderWidthPx: shWidth,
    torsoHeightPx: torsoHeight,
    hipWidthPx: hipWidth,
    shoulderAngleDeg,
    bodyYawDeg,
    hipYawDeg,
    bodyPitchDeg,
    estimatedBodyBuild,
    recommendedSize,
    overallConfidence
  };
}

export function smoothLandmarks(prev, curr, baseAlpha = 0.62) {
  if (!prev || !curr || prev.width !== curr.width || prev.height !== curr.height) return curr;
  const lerpPt = (a, b, defaultAlpha) => {
    if (!a) return b;
    if (!b) return a;
    const dist = Math.hypot(b.x - a.x, b.y - a.y);
    const alpha = dist > 14 ? Math.min(0.92, defaultAlpha + 0.24) : defaultAlpha;
    return {
      x: a.x * (1 - alpha) + b.x * alpha,
      y: a.y * (1 - alpha) + b.y * alpha,
      z: (a.z || 0) * (1 - alpha) + (b.z || 0) * alpha,
      inFrame: b.inFrame !== undefined ? b.inFrame : true,
      confidence: a.confidence * (1 - alpha) + b.confidence * alpha
    };
  };
  return buildPoseMetrics({
    nose: lerpPt(prev.nose, curr.nose, baseAlpha),
    leftEar: lerpPt(prev.leftEar, curr.leftEar, baseAlpha),
    rightEar: lerpPt(prev.rightEar, curr.rightEar, baseAlpha),
    leftShoulder: lerpPt(prev.leftShoulder, curr.leftShoulder, baseAlpha),
    rightShoulder: lerpPt(prev.rightShoulder, curr.rightShoulder, baseAlpha),
    leftElbow: lerpPt(prev.leftElbow, curr.leftElbow, Math.min(0.88, baseAlpha + 0.16)),
    rightElbow: lerpPt(prev.rightElbow, curr.rightElbow, Math.min(0.88, baseAlpha + 0.16)),
    leftWrist: lerpPt(prev.leftWrist, curr.leftWrist, Math.min(0.92, baseAlpha + 0.20)),
    rightWrist: lerpPt(prev.rightWrist, curr.rightWrist, Math.min(0.92, baseAlpha + 0.20)),
    leftHand: lerpPt(prev.leftHand, curr.leftHand, Math.min(0.92, baseAlpha + 0.20)),
    rightHand: lerpPt(prev.rightHand, curr.rightHand, Math.min(0.92, baseAlpha + 0.20)),
    leftHip: lerpPt(prev.leftHip, curr.leftHip, baseAlpha),
    rightHip: lerpPt(prev.rightHip, curr.rightHip, baseAlpha),
    leftKnee: lerpPt(prev.leftKnee, curr.leftKnee, Math.min(0.84, baseAlpha + 0.12)),
    rightKnee: lerpPt(prev.rightKnee, curr.rightKnee, Math.min(0.84, baseAlpha + 0.12)),
    leftAnkle: lerpPt(prev.leftAnkle, curr.leftAnkle, Math.min(0.84, baseAlpha + 0.12)),
    rightAnkle: lerpPt(prev.rightAnkle, curr.rightAnkle, Math.min(0.84, baseAlpha + 0.12)),
    kneesVisible: curr.kneesVisible,
    anklesVisible: curr.anklesVisible,
    neckPosition: lerpPt(prev.neckPosition, curr.neckPosition, baseAlpha),
    width: curr.width,
    height: curr.height,
    hipsEstimated: curr.hipsEstimated,
    backFacing: curr.backFacing,
    detectionMethod: curr.detectionMethod
  });
}

// ==================== GARMENT TEXTURE SHADING & SILHOUETTE SCANNER ====================

const shadedBufferCache = new Map();

function getShadedGarmentCanvas(garmentImg, garmentMeta, yawDeg, depthIntensity, isBack) {
  const key = `${garmentMeta.id}_${isBack ? "B" : "F"}_${Math.round(yawDeg / 4)}_${Math.round(depthIntensity * 10)}`;
  if (shadedBufferCache.has(key)) return shadedBufferCache.get(key);

  const w = 220;
  const h = Math.round((garmentImg.height / Math.max(1, garmentImg.width)) * w);
  const off = document.createElement("canvas");
  off.width = w;
  off.height = h;
  const ctx = off.getContext("2d", { willReadFrequently: true });
  ctx.drawImage(garmentImg, 0, 0, w, h);

  const imgData = ctx.getImageData(0, 0, w, h);
  const d = imgData.data;
  const yawSin = Math.sin((yawDeg * Math.PI) / 180);
  const halfCore = Math.max(0.24, (garmentMeta.shoulderSpanRatio || 0.54) * 0.62);
  const lx = 0.16, ly = -0.24, lz = 0.957;

  // Measure horizontal garment silhouette per row for accurate outer waist & hip 3D wrap shading
  const isDress = garmentMeta.type === "DRESS";
  const rowMidU = new Float32Array(h);
  const rowHalfW = new Float32Array(h);
  const midPix = Math.floor(w * 0.5);
  for (let y = 0; y < h; y++) {
    let minX = w, maxX = -1;
    const rowOff = y * w * 4;
    if (isDress && y > h * 0.36) {
      let seed = -1;
      for (let off = 0; off <= 24; off++) {
        if (midPix + off < w && d[rowOff + (midPix + off) * 4 + 3] > 20) { seed = midPix + off; break; }
        if (midPix - off >= 0 && d[rowOff + (midPix - off) * 4 + 3] > 20) { seed = midPix - off; break; }
      }
      if (seed >= 0) {
        minX = seed; maxX = seed;
        let gap = 0;
        for (let x = seed - 1; x >= 0; x--) {
          if (d[rowOff + x * 4 + 3] > 20) { minX = x; gap = 0; }
          else if (++gap > 2) break;
        }
        gap = 0;
        for (let x = seed + 1; x < w; x++) {
          if (d[rowOff + x * 4 + 3] > 20) { maxX = x; gap = 0; }
          else if (++gap > 2) break;
        }
      }
    } else {
      for (let x = 0; x < w; x++) {
        if (d[rowOff + x * 4 + 3] > 20) {
          if (x < minX) minX = x;
          if (x > maxX) maxX = x;
        }
      }
    }
    if (maxX >= minX) {
      rowMidU[y] = (minX + maxX + 1) / (2 * w);
      rowHalfW[y] = Math.max(0.14, (maxX - minX + 1) / (2 * w));
    } else {
      rowMidU[y] = 0.5;
      rowHalfW[y] = halfCore;
    }
  }

  for (let y = 0; y < h; y++) {
    const v = y / h;
    const ny = (v - 0.36) * 0.34 * depthIntensity;
    const hemDrop = v > 0.78 ? 1 - (v - 0.78) * 0.22 * depthIntensity : 1;
    const wLowerRaw = Math.max(0, Math.min(1, (v - 0.32) / 0.22));
    const wLower = wLowerRaw * wLowerRaw * (3 - 2 * wLowerRaw);
    const rMid = rowMidU[y];
    const rHalf = rowHalfW[y];

    for (let x = 0; x < w; x++) {
      const idx = (y * w + x) * 4;
      if (d[idx + 3] === 0) continue;
      const u = x / w;
      const tCore = Math.max(-1, Math.min(1, (u - 0.5) / halfCore));
      const tRow = Math.max(-1, Math.min(1, (u - rMid) / rHalf));
      const t = tCore * (1 - wLower) + tRow * wLower;

      const tYaw = Math.max(-1, Math.min(1, t - yawSin * 0.34 * Math.min(1.4, depthIntensity)));
      const nx = Math.max(-0.92, Math.min(0.92, t * 0.72 * depthIntensity - yawSin * 0.36));
      const nz = Math.sqrt(Math.max(0.12, 1 - nx * nx - ny * ny));
      const ndotl = Math.max(0, nx * lx + ny * ly + nz * lz);
      const fold = Math.sin(u * 22) * 0.018 * depthIntensity;

      // Soft outer waist & hip cylindrical edge darkening + gentle center-front highlight
      const edgeWrap = 1 - 0.14 * wLower * Math.pow(Math.abs(tYaw), 1.65) * Math.min(1.45, depthIntensity);
      const frontLift = 0.032 * wLower * (1 - tYaw * tYaw) * Math.min(1.3, depthIntensity);
      const shade = Math.max(0.68, Math.min(1.12, (0.76 + 0.32 * ndotl + fold + frontLift) * hemDrop * edgeWrap));

      d[idx] = Math.min(255, Math.round(d[idx] * shade));
      d[idx + 1] = Math.min(255, Math.round(d[idx + 1] * shade));
      d[idx + 2] = Math.min(255, Math.round(d[idx + 2] * shade));
    }
  }
  ctx.putImageData(imgData, 0, 0);
  off._layout = analyzeGarmentLayout(d, w, h, garmentMeta);

  if (shadedBufferCache.size > 60) shadedBufferCache.clear();
  shadedBufferCache.set(key, off);
  return off;
}

function analyzeGarmentLayout(pixels, w, h, meta) {
  const spanRatio = Math.max(0.24, meta.shoulderSpanRatio || 0.54);
  const collarRatio = Math.max(0.04, Math.min(0.28, meta.collarRatio || 0.11));
  const uLeft = 0.5 - spanRatio * 0.5;
  const uRight = 0.5 + spanRatio * 0.5;
  const xLeft = Math.floor(uLeft * w);
  const xRight = Math.ceil(uRight * w);

  const extractSleeveTube = (isLeft) => {
    const startX = isLeft ? Math.max(0, xLeft - 1) : Math.min(w - 1, xRight + 1);
    const sleeveMaxY = inferSleeveType(meta) === "HALF" ? Math.floor(h * 0.52) : Math.floor(h * 0.85);
    const rootMinYEst = Math.floor(collarRatio * 0.65 * h);

    // Find vertical opaque sleeve span right at armhole seam (stops before any gap > 5px to avoid dress skirt)
    let rootMinY = -1, rootMaxY = -1, gap = 0;
    for (let y = rootMinYEst; y < sleeveMaxY; y++) {
      const a = pixels[(y * w + startX) * 4 + 3];
      if (a > 24) {
        if (rootMinY < 0) rootMinY = y;
        rootMaxY = y;
        gap = 0;
      } else if (rootMinY >= 0) {
        gap++;
        if (gap > 5) break;
      }
    }
    if (rootMinY < 0 || rootMaxY - rootMinY < 6) return null;

    // BFS connected sleeve mask outside [xLeft, xRight] so flared skirts or hem pixels never pollute sleeves
    const mask = new Uint8Array(w * h);
    const q = [];
    for (let y = rootMinY; y <= rootMaxY; y++) {
      const idx = y * w + startX;
      if (pixels[idx * 4 + 3] > 20) {
        mask[idx] = 1;
        q.push(idx);
      }
    }
    if (q.length === 0) return null;

    let minX = startX, maxX = startX;
    for (let head = 0; head < q.length; head++) {
      const cur = q[head];
      const cx = cur % w;
      const cy = (cur - cx) / w;
      if (cx < minX) minX = cx;
      if (cx > maxX) maxX = cx;

      const tryPush = (nx, ny) => {
        if (ny < 0 || ny >= sleeveMaxY) return;
        if (isLeft && (nx < 0 || nx > xLeft)) return;
        if (!isLeft && (nx < xRight || nx >= w)) return;
        const ni = ny * w + nx;
        if (!mask[ni] && pixels[ni * 4 + 3] > 20) {
          mask[ni] = 1;
          q.push(ni);
        }
      };
      tryPush(cx - 1, cy);
      tryPush(cx + 1, cy);
      tryPush(cx, cy - 1);
      tryPush(cx, cy + 1);
    }

    const spanPx = isLeft ? (xLeft - minX) : (maxX - xRight);
    if (spanPx < Math.max(4, w * 0.025)) return null;

    const rootU = (isLeft ? xLeft : xRight) / w;
    const rootV = ((rootMinY + rootMaxY) * 0.5) / h;

    // Locate distal cuff tip center along farthest outward sleeve pixels
    let farScoreMax = -1;
    for (let i = 0; i < q.length; i++) {
      const cx = q[i] % w;
      const cy = (q[i] - cx) / w;
      const dx = (cx / w) - rootU;
      const dy = (cy / h) - rootV;
      const sc = Math.hypot(dx * 1.1, dy);
      if (sc > farScoreMax) farScoreMax = sc;
    }
    let tipUSum = 0, tipVSum = 0, tipCnt = 0;
    for (let i = 0; i < q.length; i++) {
      const cx = q[i] % w;
      const cy = (q[i] - cx) / w;
      const dx = (cx / w) - rootU;
      const dy = (cy / h) - rootV;
      const sc = Math.hypot(dx * 1.1, dy);
      if (sc >= farScoreMax * 0.90) {
        tipUSum += cx / w;
        tipVSum += cy / h;
        tipCnt++;
      }
    }
    const tipU = tipCnt > 0 ? tipUSum / tipCnt : (isLeft ? minX : maxX) / w;
    const tipV = tipCnt > 0 ? tipVSum / tipCnt : rootV + 0.14;

    const du = tipU - rootU;
    const dv = tipV - rootV;
    const axisLen = Math.hypot(du, dv) || 0.1;
    const axU = du / axisLen;
    const axV = dv / axisLen;
    // Perpendicular vector in PNG (u, v) pointing from top shoulder edge (min) to bottom armpit edge (max)
    const pU = isLeft ? axV : -axV;
    const pV = isLeft ? -axU : axU;

    const steps = 16;
    const rawProfile = [];
    for (let k = 0; k <= steps; k++) {
      const s = k / steps;
      const cu = rootU + du * s * 0.985;
      const cv = rootV + dv * s * 0.985;
      let wMin = 0, wMax = 0, found = false;
      for (let d = -0.30; d <= 0.30; d += 0.008) {
        const px = Math.round((cu + pU * d) * w);
        const py = Math.round((cv + pV * d) * h);
        if (px >= 0 && px < w && py >= 0 && py < h && mask[py * w + px]) {
          if (!found) {
            wMin = d;
            wMax = d;
            found = true;
          } else {
            wMax = d;
          }
        }
      }
      if (!found) {
        const prev = rawProfile.length ? rawProfile[rawProfile.length - 1] : { wMin: -0.07, wMax: 0.07 };
        wMin = prev.wMin;
        wMax = prev.wMax;
      }
      // Trim 0.003 inset cleanly inside antialiased border so outer contour stays crisp inside clip path
      const span = Math.max(0.02, wMax - wMin);
      const inset = Math.min(0.004, span * 0.04);
      rawProfile.push({ wMin: wMin + inset, wMax: wMax - inset });
    }

    // Smooth perpendicular tube profile gently so cuff & shoulder transition evenly
    const profile = rawProfile.map((cur, k) => {
      if (k === 0 || k === steps) return cur;
      const pr = rawProfile[k - 1], nx = rawProfile[k + 1];
      return {
        wMin: pr.wMin * 0.25 + cur.wMin * 0.5 + nx.wMin * 0.25,
        wMax: pr.wMax * 0.25 + cur.wMax * 0.5 + nx.wMax * 0.25
      };
    });

    return {
      rootU, rootV, tipU, tipV, du, dv, pU, pV,
      rootMinV: rootMinY / h,
      rootMaxV: rootMaxY / h,
      profile
    };
  };

  // Row silhouette scan for Dresses & Pants
  const scanRowSpan = (y, xStart, xEnd) => {
    let minX = xEnd, maxX = -1;
    for (let x = xStart; x < xEnd; x++) {
      if (pixels[(y * w + x) * 4 + 3] > 24) {
        if (x < minX) minX = x;
        if (x > maxX) maxX = x;
      }
    }
    return maxX >= minX ? { minU: minX / w, maxU: (maxX + 1) / w } : null;
  };

  // Center-outward torso/skirt row scan ignores external dangling full sleeves (e.g. Ethnic Kurti)
  const scanCoreSpan = (y) => {
    const midX = Math.floor(w * 0.5);
    let seed = -1;
    for (let off = 0; off <= 24; off++) {
      if (midX + off < w && pixels[(y * w + (midX + off)) * 4 + 3] > 24) { seed = midX + off; break; }
      if (midX - off >= 0 && pixels[(y * w + (midX - off)) * 4 + 3] > 24) { seed = midX - off; break; }
    }
    if (seed < 0) return scanRowSpan(y, 0, w);
    let minX = seed, maxX = seed, gap = 0;
    for (let x = seed - 1; x >= 0; x--) {
      if (pixels[(y * w + x) * 4 + 3] > 24) { minX = x; gap = 0; }
      else if (++gap > 2) break;
    }
    gap = 0;
    for (let x = seed + 1; x < w; x++) {
      if (pixels[(y * w + x) * 4 + 3] > 24) { maxX = x; gap = 0; }
      else if (++gap > 2) break;
    }
    return { minU: minX / w, maxU: (maxX + 1) / w };
  };

  const fullRows = [];
  const coreRows = [];
  const leftLegRows = [];
  const rightLegRows = [];
  const halfX = Math.floor(w * 0.5);
  for (let y = 0; y < h; y++) {
    fullRows.push(scanRowSpan(y, 0, w));
    coreRows.push(scanCoreSpan(y));
    leftLegRows.push(scanRowSpan(y, 0, halfX));
    rightLegRows.push(scanRowSpan(y, halfX, w));
  }

  return {
    uLeft, uRight, xLeft, xRight,
    leftTube: extractSleeveTube(true),
    rightTube: extractSleeveTube(false),
    fullRows, coreRows, leftLegRows, rightLegRows
  };
}

function sampleTubeProfile(tube, s) {
  const arr = tube.profile;
  const f = Math.max(0, Math.min(arr.length - 1, s * (arr.length - 1)));
  const i0 = Math.floor(f);
  const i1 = Math.min(arr.length - 1, i0 + 1);
  const t = f - i0;
  return {
    wMin: arr[i0].wMin * (1 - t) + arr[i1].wMin * t,
    wMax: arr[i0].wMax * (1 - t) + arr[i1].wMax * t
  };
}

function sampleRowBounds(rows, v, h, fallbackMinU, fallbackMaxU) {
  const yi = Math.max(0, Math.min(rows.length - 1, Math.round(v * h)));
  if (rows[yi]) return rows[yi];
  for (let d = 1; d < 24; d++) {
    if (yi - d >= 0 && rows[yi - d]) return rows[yi - d];
    if (yi + d < rows.length && rows[yi + d]) return rows[yi + d];
  }
  return { minU: fallbackMinU, maxU: fallbackMaxU };
}

// ==================== PUBLIC OVERLAY DISPATCHER ====================

export function renderOverlayOnCanvas(targetCanvas, sourceEl, landmarks, garmentImg, garmentMeta, opts) {
  const w = targetCanvas.width;
  const h = targetCanvas.height;
  const ctx = targetCanvas.getContext("2d");
  ctx.clearRect(0, 0, w, h);

  if (opts.mirrorSource) {
    ctx.save();
    ctx.translate(w, 0);
    ctx.scale(-1, 1);
    ctx.drawImage(sourceEl, 0, 0, w, h);
    ctx.restore();
  } else {
    ctx.drawImage(sourceEl, 0, 0, w, h);
  }

  if (garmentImg && garmentMeta && landmarks) {
    if (garmentMeta.type === "TROUSERS") {
      draw3DArticulatedPantsMesh(ctx, landmarks, garmentImg, garmentMeta, opts, h);
    } else if (garmentMeta.type === "DRESS") {
      draw3DArticulatedDressMesh(ctx, landmarks, garmentImg, garmentMeta, opts, h);
    } else if (opts.mode3D) {
      draw3DArticulatedClothMesh(ctx, landmarks, garmentImg, garmentMeta, opts);
    } else {
      draw2DAffineCloth(ctx, landmarks, garmentImg, garmentMeta, opts);
    }
  }

  if (opts.showLandmarks && landmarks) {
    drawPoseSkeleton(ctx, landmarks, w, h);
  }
}

function draw2DAffineCloth(ctx, landmarks, garmentImg, meta, opts) {
  const fitMult = (meta.fitDefault || 1) * (opts.scale || 1);
  const spanRatio = Math.max(0.25, meta.shoulderSpanRatio || 0.54);
  const collarRatio = Math.max(0.03, Math.min(0.30, meta.collarRatio || 0.11));

  const targetW = (landmarks.shoulderWidthPx * 1.24 / spanRatio) * fitMult;
  const naturalH = targetW * (garmentImg.height / Math.max(1, garmentImg.width));
  const desiredH = (landmarks.torsoHeightPx * 1.18) / Math.max(0.35, 1 - collarRatio);
  const hScale = Math.max(0.90, Math.min(1.18, desiredH / Math.max(1, naturalH)));
  const targetH = naturalH * hScale;

  const anchorX = (landmarks.neckPosition.x * 0.65 + landmarks.shoulderMid.x * 0.35) + (opts.offsetX || 0) * landmarks.shoulderWidthPx;
  const anchorY = (landmarks.neckPosition.y * 0.88 + landmarks.shoulderMid.y * 0.12) + (opts.offsetY || 0) * landmarks.torsoHeightPx;
  const rotRad = ((landmarks.shoulderAngleDeg + (opts.tiltDeg || 0)) * Math.PI) / 180;

  ctx.save();
  ctx.globalAlpha = Math.max(0.3, Math.min(1, opts.opacity ?? 1));
  ctx.translate(anchorX, anchorY);
  ctx.rotate(rotRad);
  ctx.drawImage(garmentImg, -targetW / 2, -targetH * collarRatio, targetW, targetH);
  ctx.restore();
}

// ==================== SMOOTH CURVED SLEEVES (HALF CLAMP + ARMPIT PIVOT + 2-SEG FULL) ====================

function inferSleeveType(meta) {
  if (meta.sleeveType) return meta.sleeveType;
  if (meta.type === "TSHIRT") return "HALF";
  if (meta.type === "TROUSERS") return "NONE";
  return "FULL";
}

function unitVec(dx, dy, fallbackX, fallbackY) {
  const len = Math.hypot(dx, dy);
  if (len < 1e-4) return { x: fallbackX, y: fallbackY, len: 0 };
  return { x: dx / len, y: dy / len, len };
}

function evalQuadBezier(p0, p1, p2, t) {
  const u = 1 - t;
  return {
    x: u * u * p0.x + 2 * u * t * p1.x + t * t * p2.x,
    y: u * u * p0.y + 2 * u * t * p1.y + t * t * p2.y
  };
}

function evalQuadTangent(p0, p1, p2, t) {
  const u = 1 - t;
  const tx = 2 * u * (p1.x - p0.x) + 2 * t * (p2.x - p1.x);
  const ty = 2 * u * (p1.y - p0.y) + 2 * t * (p2.y - p1.y);
  return unitVec(tx, ty, 0, 1);
}

function computeArmChain(shoulder, elbow, wrist, imageLeftSide, shoulderWidthPx, torsoDrop, sleeveType) {
  const restDeg = imageLeftSide ? 112 : 68;
  const restRad = (restDeg * Math.PI) / 180;
  const restDir = { x: Math.cos(restRad), y: Math.sin(restRad) };

  let upperVec = { x: restDir.x * shoulderWidthPx * 0.85, y: restDir.y * shoulderWidthPx * 0.85 };
  let hasElbow = false;
  if (elbow && elbow.confidence >= 0.16) {
    const d = Math.hypot(elbow.x - shoulder.x, elbow.y - shoulder.y);
    if (d >= 12) {
      upperVec = { x: elbow.x - shoulder.x, y: elbow.y - shoulder.y };
      hasElbow = true;
    }
  }
  const upperLen = Math.hypot(upperVec.x, upperVec.y);
  const upperDir = unitVec(upperVec.x, upperVec.y, restDir.x, restDir.y);

  // Measure lift angle relative to natural downward rest direction
  const upperDeg = (Math.atan2(upperDir.y, upperDir.x) * 180) / Math.PI;
  let deltaDeg = upperDeg - restDeg;
  while (deltaDeg > 180) deltaDeg -= 360;
  while (deltaDeg < -180) deltaDeg += 360;
  const liftDeg = Math.abs(deltaDeg);

  // Armpit pivot constraint: when arm angle rises above 60 degrees, keep armpit constrained around shoulder socket
  const above60Factor = Math.max(0, Math.min(1, (liftDeg - 60) / 70));

  let foreDir = upperDir;
  let foreLen = Math.max(shoulderWidthPx * 0.72, upperLen * 0.86);
  if (hasElbow && wrist && wrist.confidence >= 0.16) {
    const fx = wrist.x - elbow.x;
    const fy = wrist.y - elbow.y;
    const fDist = Math.hypot(fx, fy);
    if (fDist >= 12) {
      foreDir = { x: fx / fDist, y: fy / fDist };
      foreLen = fDist;
    }
  }

  return {
    restDir,
    upperDir,
    upperLen,
    foreDir,
    foreLen,
    liftDeg,
    above60Factor,
    sleeveType
  };
}

function drawCurvedSleeveMesh(ctx, shadedCanvas, tube, sCapPt, sPitPt, sBone, chain, imageLeftSide, landmarks, fitMult, opacity) {
  if (!tube || chain.sleeveType === "SLEEVELESS" || chain.sleeveType === "NONE") return;
  const sw = shadedCanvas.width;
  const sh = shadedCanvas.height;
  const isHalf = chain.sleeveType === "HALF";

  // Armpit pivot constraint (> 60 deg lift) + snug armhole opening matching natural arm thickness
  const sideDirSign = imageLeftSide ? 1 : -1;
  const maxArmholeDia = landmarks.shoulderWidthPx * 0.30 * fitMult;
  const rawSeamDist = Math.hypot(sPitPt.x - sCapPt.x, sPitPt.y - sCapPt.y);
  const seamVec = unitVec(sPitPt.x - sCapPt.x, sPitPt.y - sCapPt.y, 0, 1);
  const armholeDia = Math.min(maxArmholeDia, Math.max(20, rawSeamDist));
  const rawPit = { x: sCapPt.x + seamVec.x * armholeDia, y: sCapPt.y + seamVec.y * armholeDia };
  const socketMid = { x: (sCapPt.x + rawPit.x) * 0.5, y: (sCapPt.y + rawPit.y) * 0.5 };

  // When lifted > 60 deg, keep armpit constrained snugly around shoulder joint (prevents batwing stretch)
  const pitTuck = landmarks.shoulderWidthPx * (0.04 + 0.05 * chain.above60Factor) * sideDirSign;
  const clampedPit = {
    x: rawPit.x + pitTuck,
    y: rawPit.y - armholeDia * 0.14 * chain.above60Factor
  };
  const rootCenter = {
    x: (socketMid.x * 0.65 + sBone.x * 0.35),
    y: (socketMid.y * 0.65 + sBone.y * 0.35) + armholeDia * 0.08
  };

  // Snug, tailored sleeve radius strictly proportional to shoulderWidthPx
  const rootHalfW = Math.max(10, armholeDia * 0.50);
  const bicepHalfW = landmarks.shoulderWidthPx * (isHalf ? 0.125 : 0.132) * fitMult;
  const cuffHalfW = landmarks.shoulderWidthPx * (isHalf ? 0.112 : 0.088) * fitMult;

  const sidePerp = (dir) => imageLeftSide ? { x: dir.y, y: -dir.x } : { x: -dir.y, y: dir.x };
  const armholeOutDir = imageLeftSide ? { x: -seamVec.y, y: seamVec.x } : { x: seamVec.y, y: -seamVec.x };

  let getFrame;
  if (isHalf) {
    // STRICT HALF-SLEEVE CLAMP: 40%-45% (43%) of upper-arm vector, curved smoothly along shoulder-elbow axis
    const clampedArmLen = Math.max(
      landmarks.shoulderWidthPx * 0.25,
      Math.min(landmarks.shoulderWidthPx * 0.44, chain.upperLen * 0.43)
    );
    const p0 = rootCenter;
    // Gentle 4% outward shoulder cap curve ONLY (eliminates giant horizontal shoulder puffs!)
    const capBulge = landmarks.shoulderWidthPx * 0.032 * fitMult;
    const p1 = {
      x: p0.x + chain.upperDir.x * (clampedArmLen * 0.45) + armholeOutDir.x * capBulge,
      y: p0.y + chain.upperDir.y * (clampedArmLen * 0.45) + armholeOutDir.y * capBulge
    };
    const p2 = {
      x: p0.x + chain.upperDir.x * clampedArmLen,
      y: p0.y + chain.upperDir.y * clampedArmLen
    };

    getFrame = (s) => {
      const center = evalQuadBezier(p0, p1, p2, s);
      const tang = evalQuadTangent(p0, p1, p2, s);
      const nrm = sidePerp(tang);
      const ease = s * s * (3 - 2 * s);
      const halfW = rootHalfW * (1 - ease) + cuffHalfW * ease + Math.sin(s * Math.PI) * bicepHalfW * 0.04;
      return { center, nrm, halfW };
    };
  } else {
    // FULL-SLEEVE 2-SEGMENT GEOMETRY (Upper arm + Quadratic Bezier elbow joint + Forearm to Wrist)
    const upperDist = Math.max(landmarks.shoulderWidthPx * 0.48, Math.min(landmarks.shoulderWidthPx * 1.18, chain.upperLen * 0.96));
    const foreDist = Math.max(landmarks.shoulderWidthPx * 0.44, Math.min(landmarks.shoulderWidthPx * 1.14, chain.foreLen * 0.90));

    const pShoulder = rootCenter;
    const pElbow = { x: pShoulder.x + chain.upperDir.x * upperDist, y: pShoulder.y + chain.upperDir.y * upperDist };
    const pWrist = { x: pElbow.x + chain.foreDir.x * foreDist, y: pElbow.y + chain.foreDir.y * foreDist };

    const sElStart = 0.34, sElMid = 0.52, sElEnd = 0.70;
    const lerpPt = (a, b, t) => ({ x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t });
    const elbP0 = lerpPt(pShoulder, pElbow, sElStart / sElMid);
    const elbP2 = lerpPt(pElbow, pWrist, (sElEnd - sElMid) / (1 - sElMid));

    // Subtle curved deltoid transition at upper arm start (no puffy overhang)
    const capBulge = landmarks.shoulderWidthPx * 0.03 * fitMult;
    const capTarget = lerpPt(pShoulder, pElbow, 0.24 / sElMid);
    const capCtrl = {
      x: pShoulder.x + chain.upperDir.x * (upperDist * 0.14) + armholeOutDir.x * capBulge,
      y: pShoulder.y + chain.upperDir.y * (upperDist * 0.14) + armholeOutDir.y * capBulge
    };

    getFrame = (s) => {
      let center, tang;
      if (s < 0.24) {
        const lt = s / 0.24;
        center = evalQuadBezier(pShoulder, capCtrl, capTarget, lt);
        tang = evalQuadTangent(pShoulder, capCtrl, capTarget, lt);
      } else if (s <= sElStart) {
        const lt = s / sElMid;
        center = lerpPt(pShoulder, pElbow, lt);
        tang = chain.upperDir;
      } else if (s < sElEnd) {
        const lt = (s - sElStart) / (sElEnd - sElStart);
        center = evalQuadBezier(elbP0, pElbow, elbP2, lt);
        tang = evalQuadTangent(elbP0, pElbow, elbP2, lt);
      } else {
        const lt = (s - sElMid) / (1 - sElMid);
        center = lerpPt(pElbow, pWrist, lt);
        tang = chain.foreDir;
      }
      const nrm = sidePerp(tang);
      const ease = s * s * (3 - 2 * s);
      const halfW = rootHalfW * (1 - ease) + cuffHalfW * ease + Math.sin(s * Math.PI) * bicepHalfW * 0.04;
      return { center, nrm, halfW };
    };
  }

  const segs = isHalf ? 10 : 16;
  const strips = 4;

  // Ensure rounded deltoid shoulder cap transitions along shoulder-to-arm curve (never spikes upward above topL/topR)
  const shoulderCap = {
    x: sCapPt.x + sideDirSign * 2.5,
    y: sCapPt.y + 1.0
  };
  const armGoingDown = chain.upperDir.y > 0.20;

  const sleevePt = (s, wNorm) => {
    const t = (wNorm + 1) * 0.5;
    const seamPt = {
      x: shoulderCap.x + (clampedPit.x - shoulderCap.x) * t,
      y: shoulderCap.y + (clampedPit.y - shoulderCap.y) * t
    };
    if (s <= 0.001) return seamPt;
    const { center, nrm, halfW } = getFrame(s);
    const px = center.x + nrm.x * wNorm * halfW;
    let py = center.y + nrm.y * wNorm * halfW;
    // Prevent sleeve top outline from peeking above shoulder seam line when arm is lowered
    if (armGoingDown && wNorm < 0 && s < 0.30 && py < shoulderCap.y + 1.5) {
      py = shoulderCap.y + 1.5 + (shoulderCap.y + 1.5 - py) * 0.15;
    }
    if (s < 0.28) {
      const k = Math.pow(1 - s / 0.28, 1.5);
      return { x: px * (1 - k) + seamPt.x * k, y: py * (1 - k) + seamPt.y * k };
    }
    return { x: px, y: py };
  };

  // Sample exact smooth curve silhouette path for razor-sharp antialiased clipping around shoulder & sleeve
  const topEdge = [];
  const botEdge = [];
  const clipSteps = isHalf ? 10 : 16;
  for (let k = 0; k <= clipSteps; k++) {
    const sk = k / clipSteps;
    topEdge.push(sleevePt(sk, -1));
    botEdge.push(sleevePt(sk, 1));
  }

  ctx.save();
  ctx.globalAlpha = opacity;
  ctx.imageSmoothingEnabled = true;
  ctx.imageSmoothingQuality = "high";

  ctx.beginPath();
  ctx.moveTo(topEdge[0].x, topEdge[0].y);
  for (let k = 1; k < topEdge.length - 1; k++) {
    const mx = (topEdge[k].x + topEdge[k + 1].x) * 0.5;
    const my = (topEdge[k].y + topEdge[k + 1].y) * 0.5;
    ctx.quadraticCurveTo(topEdge[k].x, topEdge[k].y, mx, my);
  }
  ctx.lineTo(topEdge[topEdge.length - 1].x, topEdge[topEdge.length - 1].y);
  ctx.lineTo(botEdge[botEdge.length - 1].x, botEdge[botEdge.length - 1].y);
  for (let k = botEdge.length - 2; k >= 1; k--) {
    const mx = (botEdge[k].x + botEdge[k - 1].x) * 0.5;
    const my = (botEdge[k].y + botEdge[k - 1].y) * 0.5;
    ctx.quadraticCurveTo(botEdge[k].x, botEdge[k].y, mx, my);
  }
  ctx.lineTo(botEdge[0].x, botEdge[0].y);
  ctx.closePath();
  ctx.clip();

  for (let i = 0; i < segs; i++) {
    const s0 = i / segs;
    const s1 = (i + 1) / segs;
    const pr0 = sampleTubeProfile(tube, s0);
    const pr1 = sampleTubeProfile(tube, s1);

    const cu0 = tube.rootU + tube.du * s0 * 0.985;
    const cv0 = tube.rootV + tube.dv * s0 * 0.985;
    const cu1 = tube.rootU + tube.du * s1 * 0.985;
    const cv1 = tube.rootV + tube.dv * s1 * 0.985;

    for (let j = 0; j < strips; j++) {
      const f0 = j / strips;
      const f1 = (j + 1) / strips;
      const w0 = -1 + 2 * f0;
      const w1 = -1 + 2 * f1;

      const d00 = sleevePt(s0, w0), d10 = sleevePt(s1, w0);
      const d01 = sleevePt(s0, w1), d11 = sleevePt(s1, w1);

      let sv00, sv01;
      if (i === 0) {
        sv00 = { x: tube.rootU * sw, y: (tube.rootMinV + (tube.rootMaxV - tube.rootMinV) * f0) * sh };
        sv01 = { x: tube.rootU * sw, y: (tube.rootMinV + (tube.rootMaxV - tube.rootMinV) * f1) * sh };
      } else {
        const off00 = pr0.wMin + (pr0.wMax - pr0.wMin) * f0;
        const off01 = pr0.wMin + (pr0.wMax - pr0.wMin) * f1;
        sv00 = { x: (cu0 + tube.pU * off00) * sw, y: (cv0 + tube.pV * off00) * sh };
        sv01 = { x: (cu0 + tube.pU * off01) * sw, y: (cv0 + tube.pV * off01) * sh };
      }
      const off10 = pr1.wMin + (pr1.wMax - pr1.wMin) * f0;
      const off11 = pr1.wMin + (pr1.wMax - pr1.wMin) * f1;
      const sv10 = { x: (cu1 + tube.pU * off10) * sw, y: (cv1 + tube.pV * off10) * sh };
      const sv11 = { x: (cu1 + tube.pU * off11) * sw, y: (cv1 + tube.pV * off11) * sh };

      drawTexturedTriangle(ctx, shadedCanvas, sv00, sv10, sv11, d00, d10, d11);
      drawTexturedTriangle(ctx, shadedCanvas, sv00, sv11, sv01, d00, d11, d01);
    }
  }
  ctx.restore();
}

// ==================== TORSO + DETACHED SLEEVES RENDERER ====================

function computeTorsoCorners(landmarks, shadedCanvas, meta, opts, bottomRatio = 0.90) {
  const sw = shadedCanvas.width;
  const sh = shadedCanvas.height;
  const spanRatio = Math.max(0.24, meta.shoulderSpanRatio || 0.54);
  const collarRatio = Math.max(0.03, Math.min(0.30, meta.collarRatio || 0.11));
  const fitMult = (meta.fitDefault || 1) * (opts.scale || 1);
  const depth = Math.max(0.2, Math.min(1.6, opts.depth ?? 1.05));

  const isImgLeftAnatomicalLeft = landmarks.leftShoulder.x <= landmarks.rightShoulder.x;
  const imgShoulders = isImgLeftAnatomicalLeft
    ? [landmarks.leftShoulder, landmarks.rightShoulder]
    : [landmarks.rightShoulder, landmarks.leftShoulder];
  const imgHips = landmarks.rightHip.x <= landmarks.leftHip.x
    ? [landmarks.rightHip, landmarks.leftHip]
    : [landmarks.leftHip, landmarks.rightHip];

  const anchorX = (landmarks.neckPosition.x * 0.65 + landmarks.shoulderMid.x * 0.35) + (opts.offsetX || 0) * landmarks.shoulderWidthPx;
  const anchorY = (landmarks.neckPosition.y * 0.88 + landmarks.shoulderMid.y * 0.12) + (opts.offsetY || 0) * landmarks.torsoHeightPx;
  const shiftX = anchorX - landmarks.shoulderMid.x;
  const shiftY = anchorY - landmarks.shoulderMid.y;

  const yawRad = ((landmarks.bodyYawDeg || 0) * Math.PI) / 180;
  const yawSin = Math.sin(yawRad);
  const hipYawRad = ((landmarks.hipYawDeg ?? landmarks.bodyYawDeg ?? 0) * Math.PI) / 180;
  const hipYawSin = Math.sin(hipYawRad);
  const widthExpand = 1.18 * fitMult;
  const nearScaleL = 1 - 0.08 * yawSin * depth;
  const nearScaleR = 1 + 0.08 * yawSin * depth;
  const hipNearScaleL = 1 - 0.09 * hipYawSin * depth;
  const hipNearScaleR = 1 + 0.09 * hipYawSin * depth;

  const expand = (mid, pt, sx, ox, oy, pScale) => ({
    x: mid.x + (pt.x - mid.x) * sx * pScale + ox,
    y: mid.y + (pt.y - mid.y) * pScale + oy
  });

  const naturalH = ((landmarks.shoulderWidthPx * widthExpand) / spanRatio) * (sh / Math.max(1, sw));
  const torsoDrop = Math.max(landmarks.torsoHeightPx * 1.08, naturalH * (bottomRatio - collarRatio));
  const hipExpand = Math.max(widthExpand * 0.92, (landmarks.shoulderWidthPx * widthExpand * 0.86) / Math.max(20, landmarks.hipWidthPx));

  let topL = expand(landmarks.shoulderMid, imgShoulders[0], widthExpand, shiftX, shiftY, nearScaleL);
  let topR = expand(landmarks.shoulderMid, imgShoulders[1], widthExpand, shiftX, shiftY, nearScaleR);
  let botL = expand(landmarks.hipMid, imgHips[0], hipExpand, shiftX, shiftY + (torsoDrop - landmarks.torsoHeightPx) * 0.82, hipNearScaleL);
  let botR = expand(landmarks.hipMid, imgHips[1], hipExpand, shiftX, shiftY + (torsoDrop - landmarks.torsoHeightPx) * 0.82, hipNearScaleR);

  if (Math.abs(opts.tiltDeg || 0) > 0.05) {
    const rad = (opts.tiltDeg * Math.PI) / 180;
    const rot = (pt) => {
      const dx = pt.x - anchorX, dy = pt.y - anchorY;
      return { x: anchorX + dx * Math.cos(rad) - dy * Math.sin(rad), y: anchorY + dx * Math.sin(rad) + dy * Math.cos(rad) };
    };
    topL = rot(topL); topR = rot(topR); botL = rot(botL); botR = rot(botR);
  }

  return {
    topL, topR, botL, botR,
    imgShoulders, imgHips, isImgLeftAnatomicalLeft,
    torsoDrop, yawSin, hipYawSin, depth, spanRatio, collarRatio, fitMult,
    garmentType: meta?.type || "TSHIRT"
  };
}

function getTorsoSurfaceOpts(meta, isDressBodice = false) {
  if (isDressBodice) {
    return {
      isDressBodice: true,
      waistIn: meta?.garmentLength === "KNEE" ? 0.052 : 0.072,
      hipOut: 0,
      hemArch: 0
    };
  }
  const type = meta?.type || "TSHIRT";
  if (type === "JACKET") {
    return { isDressBodice: false, waistIn: 0.030, hipOut: 0.024, hemArch: 0.072 };
  }
  if (type === "SHIRT") {
    return { isDressBodice: false, waistIn: 0.048, hipOut: 0.040, hemArch: 0.105 };
  }
  return { isDressBodice: false, waistIn: 0.044, hipOut: 0.038, hemArch: 0.088 };
}

function evalTorsoSurfacePoint(geom, nu, nv, surfaceOpts = {}) {
  const nvC = Math.max(0, Math.min(1, nv));
  const tRaw = Math.max(-1, Math.min(1, (nu - 0.5) * 2));
  const depthNorm = Math.max(0.2, Math.min(1.6, geom.depth));

  const topMidX = (geom.topL.x + geom.topR.x) * 0.5;
  const topMidY = (geom.topL.y + geom.topR.y) * 0.5;
  const botMidX = (geom.botL.x + geom.botR.x) * 0.5;
  const botMidY = (geom.botL.y + geom.botR.y) * 0.5;

  // Allow collar tips slightly above nv=0 to follow shoulder-to-hip centerline cleanly
  const rowCx = topMidX + (botMidX - topMidX) * nv;
  const rowCy = topMidY + (botMidY - topMidY) * nv;

  let contourScale = 1.0;
  if (surfaceOpts.isDressBodice) {
    const wT = Math.max(0, (nvC - 0.18) / 0.82);
    contourScale = 1 - (surfaceOpts.waistIn ?? 0.068) * (0.5 - 0.5 * Math.cos(Math.PI * wT));
  } else {
    const waistBell = Math.exp(-Math.pow((nvC - 0.56) / 0.21, 2));
    const hipSwell = Math.sin(Math.max(0, (nvC - 0.62) / 0.38) * Math.PI * 0.58);
    contourScale = 1 - (surfaceOpts.waistIn ?? 0.044) * waistBell + (surfaceOpts.hipOut ?? 0.038) * hipSwell;
  }

  const halfSpanX = ((geom.topR.x - geom.topL.x) * (1 - nv) + (geom.botR.x - geom.botL.x) * nv) * 0.5 * contourScale;
  const halfSpanY = ((geom.topR.y - geom.topL.y) * (1 - nv) + (geom.botR.y - geom.botL.y) * nv) * 0.5 * contourScale;

  const cylArcT = Math.sin(tRaw * Math.PI * 0.44) / Math.sin(Math.PI * 0.44);
  const wrapXBlend = Math.min(0.42, 0.26 * depthNorm) * Math.max(0, Math.min(1, nvC * 1.35));
  const tWrapped = tRaw + (cylArcT - tRaw) * wrapXBlend;

  let x = rowCx + halfSpanX * tWrapped;
  let y = rowCy + halfSpanY * tWrapped;

  const zEllip = Math.sqrt(Math.max(0, 1 - tRaw * tRaw));
  const localYawSin = geom.yawSin * (1 - nvC * 0.72) + (geom.hipYawSin ?? geom.yawSin) * (nvC * 0.72);
  const rowW = Math.hypot(halfSpanX * 2, halfSpanY * 2);

  x += localYawSin * (0.45 * zEllip + 0.55 * (1 - tRaw * tRaw)) * rowW * 0.068 * depthNorm;

  const chestWave = Math.sin(Math.min(1, nvC * 1.15) * Math.PI);
  y -= zEllip * chestWave * geom.torsoDrop * 0.022 * depthNorm;

  const downAxis = unitVec(botMidX - topMidX, botMidY - topMidY, 0, 1);
  if (surfaceOpts.isDressBodice) {
    const waistWave = Math.pow(nvC, 1.35);
    const waistDip = zEllip * waistWave * rowW * 0.036 * depthNorm;
    x += downAxis.x * waistDip;
    y += downAxis.y * waistDip;
  } else {
    const hemProgress = Math.pow(Math.max(0, (nvC - 0.25) / 0.75), 1.45);
    const centerDipFrac = (1 - tRaw * tRaw) * 0.65 + zEllip * 0.35;
    const cornerLiftFrac = tRaw * tRaw * 0.42;
    const hemArchAmp = rowW * (surfaceOpts.hemArch ?? 0.088) * (0.42 + 0.58 * depthNorm);
    const hemShift = hemArchAmp * hemProgress * (centerDipFrac - cornerLiftFrac);
    x += downAxis.x * hemShift;
    y += downAxis.y * hemShift;
  }

  return { x, y };
}

function drawTorsoCoreMesh(ctx, shadedCanvas, geom, vTop, vBot, opacity, vShoulderL = vTop, vShoulderR = vTop, surfaceOpts = {}) {
  const sw = shadedCanvas.width;
  const sh = shadedCanvas.height;
  const uLeft = 0.5 - geom.spanRatio * 0.5;
  const uRight = 0.5 + geom.spanRatio * 0.5;

  // Map outer torso corners directly to true PNG shoulder seam V (eliminates transparent corner notch!)
  const vTopAt = (u) => {
    const dCenter = Math.abs(u - 0.5) / Math.max(0.10, geom.spanRatio * 0.5);
    const slopeT = Math.max(0, Math.min(1, (dCenter - 0.42) / 0.58));
    const sEdge = u < 0.5 ? vShoulderL : vShoulderR;
    return vTop + (sEdge - vTop) * Math.pow(slopeT, 1.15);
  };

  const mapCoreUV = (u, v) => {
    const nu = (u - uLeft) / (uRight - uLeft);
    const localVTop = vTopAt(u);
    const nv = (v - localVTop) / Math.max(0.15, vBot - localVTop);
    return evalTorsoSurfacePoint(geom, nu, nv, surfaceOpts);
  };

  const cols = 14;
  const rows = 12;
  ctx.save();
  ctx.globalAlpha = opacity;
  for (let c = 0; c < cols; c++) {
    const u0 = uLeft + (uRight - uLeft) * (c / cols);
    const u1 = uLeft + (uRight - uLeft) * ((c + 1) / cols);
    const vt0 = vTopAt(u0);
    const vt1 = vTopAt(u1);

    for (let r = 0; r < rows; r++) {
      const f0 = r / rows;
      const f1 = (r + 1) / rows;
      const svY00 = r === 0 ? Math.max(0, vt0 - 0.025) : vt0 + (vBot - vt0) * f0;
      const svY10 = r === 0 ? Math.max(0, vt1 - 0.025) : vt1 + (vBot - vt1) * f0;
      const svY01 = vt0 + (vBot - vt0) * f1;
      const svY11 = vt1 + (vBot - vt1) * f1;

      const p00 = mapCoreUV(u0, svY00), p10 = mapCoreUV(u1, svY10);
      const p01 = mapCoreUV(u0, svY01), p11 = mapCoreUV(u1, svY11);

      const s00 = { x: u0 * sw, y: svY00 * sh }, s10 = { x: u1 * sw, y: svY10 * sh };
      const s01 = { x: u0 * sw, y: svY01 * sh }, s11 = { x: u1 * sw, y: svY11 * sh };

      drawTexturedTriangle(ctx, shadedCanvas, s00, s10, s11, p00, p10, p11);
      drawTexturedTriangle(ctx, shadedCanvas, s00, s11, s01, p00, p11, p01);
    }
  }
  ctx.restore();
}

function draw3DArticulatedClothMesh(ctx, landmarks, garmentImg, meta, opts) {
  const depth = Math.max(0.2, Math.min(1.6, opts.depth ?? 1.05));
  const opacity = Math.max(0.3, Math.min(1, opts.opacity ?? 1));
  const shadedCanvas = getShadedGarmentCanvas(garmentImg, meta, landmarks.bodyYawDeg || 0, depth, Boolean(opts.isBack));
  const layout = shadedCanvas._layout;
  const geom = computeTorsoCorners(landmarks, shadedCanvas, meta, opts, 0.92);
  const surfaceOpts = getTorsoSurfaceOpts(meta, false);

  // 1. Draw smooth curved sleeves first underneath the tailored shoulder seam
  const sleeveType = inferSleeveType(meta);
  const renderSleeves = () => {
    if (sleeveType === "SLEEVELESS" || sleeveType === "NONE") return;
    const leftArmEl = geom.isImgLeftAnatomicalLeft ? landmarks.leftElbow : landmarks.rightElbow;
    const leftArmWr = geom.isImgLeftAnatomicalLeft ? landmarks.leftWrist : landmarks.rightWrist;
    const rightArmEl = geom.isImgLeftAnatomicalLeft ? landmarks.rightElbow : landmarks.leftElbow;
    const rightArmWr = geom.isImgLeftAnatomicalLeft ? landmarks.rightWrist : landmarks.leftWrist;

    const leftChain = computeArmChain(geom.imgShoulders[0], leftArmEl, leftArmWr, true, landmarks.shoulderWidthPx, geom.torsoDrop, sleeveType);
    const rightChain = computeArmChain(geom.imgShoulders[1], rightArmEl, rightArmWr, false, landmarks.shoulderWidthPx, geom.torsoDrop, sleeveType);

    const vSpan = Math.max(0.25, 0.94 - geom.collarRatio);
    const lMaxV = layout.leftTube ? layout.leftTube.rootMaxV : 0.34;
    const rMaxV = layout.rightTube ? layout.rightTube.rootMaxV : 0.34;
    const pitFracL = Math.max(0.18, Math.min(0.34, (lMaxV - geom.collarRatio) / vSpan));
    const pitFracR = Math.max(0.18, Math.min(0.34, (rMaxV - geom.collarRatio) / vSpan));

    const pitL = evalTorsoSurfacePoint(geom, 0, pitFracL, surfaceOpts);
    const pitR = evalTorsoSurfacePoint(geom, 1, pitFracR, surfaceOpts);

    drawCurvedSleeveMesh(ctx, shadedCanvas, layout.leftTube, geom.topL, pitL, geom.imgShoulders[0], leftChain, true, landmarks, geom.fitMult, opacity);
    drawCurvedSleeveMesh(ctx, shadedCanvas, layout.rightTube, geom.topR, pitR, geom.imgShoulders[1], rightChain, false, landmarks, geom.fitMult, opacity);
  };

  renderSleeves();
  // 2. Draw crisp cylindrical torso & waist/hip mesh with contoured side seams & curved bottom hem
  const vTopBase = Math.max(0.06, geom.collarRatio);
  const vShL = layout.leftTube ? Math.max(vTopBase, layout.leftTube.rootMinV) : Math.max(vTopBase, 0.14);
  const vShR = layout.rightTube ? Math.max(vTopBase, layout.rightTube.rootMinV) : Math.max(vTopBase, 0.14);
  drawTorsoCoreMesh(ctx, shadedCanvas, geom, vTopBase, 0.94, opacity, vShL, vShR, surfaceOpts);
}

let _fadeScratch = null;
function getFadeScratch(w, h) {
  if (!_fadeScratch) _fadeScratch = document.createElement("canvas");
  if (_fadeScratch.width !== w || _fadeScratch.height !== h) {
    _fadeScratch.width = w;
    _fadeScratch.height = h;
  }
  const fctx = _fadeScratch.getContext("2d");
  fctx.setTransform(1, 0, 0, 1, 0, 0);
  fctx.clearRect(0, 0, w, h);
  return fctx;
}

function compositeWithGracefulBottomFade(targetCtx, scratchCtx, canvasH, opacity, shouldFade) {
  if (shouldFade) {
    scratchCtx.save();
    scratchCtx.globalCompositeOperation = "destination-in";
    const grad = scratchCtx.createLinearGradient(0, canvasH * 0.78, 0, canvasH * 0.99);
    grad.addColorStop(0, "rgba(0,0,0,1)");
    grad.addColorStop(1, "rgba(0,0,0,0)");
    scratchCtx.fillStyle = grad;
    scratchCtx.fillRect(0, 0, scratchCtx.canvas.width, canvasH);
    scratchCtx.restore();
  }
  targetCtx.save();
  targetCtx.globalAlpha = opacity;
  targetCtx.drawImage(scratchCtx.canvas, 0, 0);
  targetCtx.restore();
}

// ==================== LOWER-BODY ARTICULATED PANTS MESH ====================

function draw3DArticulatedPantsMesh(ctx, landmarks, garmentImg, meta, opts, canvasH) {
  const depth = Math.max(0.2, Math.min(1.6, opts.depth ?? 1.05));
  const opacity = Math.max(0.3, Math.min(1, opts.opacity ?? 1));
  const fitMult = (meta.fitDefault || 1) * (opts.scale || 1);
  const shadedCanvas = getShadedGarmentCanvas(garmentImg, meta, landmarks.bodyYawDeg || 0, depth, Boolean(opts.isBack));
  const sw = shadedCanvas.width;
  const sh = shadedCanvas.height;
  const layout = shadedCanvas._layout;

  const fctx = getFadeScratch(ctx.canvas.width, ctx.canvas.height);

  // Anatomical left/right ordering on image
  const isLeftAnatLeft = landmarks.leftHip.x <= landmarks.rightHip.x;
  const lHip = isLeftAnatLeft ? landmarks.leftHip : landmarks.rightHip;
  const rHip = isLeftAnatLeft ? landmarks.rightHip : landmarks.leftHip;
  const lKnee = isLeftAnatLeft ? landmarks.leftKnee : landmarks.rightKnee;
  const rKnee = isLeftAnatLeft ? landmarks.rightKnee : landmarks.leftKnee;
  const lAnkle = isLeftAnatLeft ? landmarks.leftAnkle : landmarks.rightAnkle;
  const rAnkle = isLeftAnatLeft ? landmarks.rightAnkle : landmarks.leftAnkle;

  const hipSpan = Math.max(28, Math.hypot(rHip.x - lHip.x, rHip.y - lHip.y));
  const hMid = landmarks.hipMid;
  const offX = (opts.offsetX || 0) * landmarks.shoulderWidthPx;
  const offY = (opts.offsetY || 0) * landmarks.torsoHeightPx;
  const waistExpand = 1.38 * fitMult;

  const expandHip = (pt) => ({
    x: hMid.x + (pt.x - hMid.x) * waistExpand + offX,
    y: pt.y - landmarks.torsoHeightPx * 0.04 + offY
  });

  const waistL = expandHip(lHip);
  const waistR = expandHip(rHip);
  const hipMidShift = { x: (waistL.x + waistR.x) * 0.5, y: (waistL.y + waistR.y) * 0.5 + landmarks.torsoHeightPx * 0.04 };
  const crotchY = Math.max(waistL.y, waistR.y) + hipSpan * 0.44;
  const pelvisCenter = { x: hipMidShift.x, y: crotchY };
  const hipAxis = unitVec(waistR.x - waistL.x, waistR.y - waistL.y, 1, 0);
  const hipDown = { x: -hipAxis.y, y: hipAxis.x };
  const hipYawSin = Math.sin(((landmarks.hipYawDeg ?? landmarks.bodyYawDeg ?? 0) * Math.PI) / 180);
  const midTop = { x: (waistL.x + waistR.x) * 0.5, y: (waistL.y + waistR.y) * 0.5 };
  const waistHalfW = Math.max(18, Math.hypot(waistR.x - waistL.x, waistR.y - waistL.y) * 0.5);

  const mapPelvis = (nu, nv) => {
    const t = Math.max(-1, Math.min(1, (nu - 0.5) * 2));
    const zEllip = Math.sqrt(Math.max(0, 1 - t * t));
    // Monotonic smooth convex hip curve swelling over hips into upper thighs with zero crotch pinch
    const hipRoundFactor = 1 + 0.068 * Math.sin(Math.min(1, nv * 0.72) * Math.PI * 0.5) + 0.014 * Math.sin(nv * Math.PI);
    const rowHalfW = waistHalfW * hipRoundFactor;
    const cylArcT = Math.sin(t * Math.PI * 0.44) / Math.sin(Math.PI * 0.44);
    const tWrapped = t + (cylArcT - t) * Math.min(0.40, 0.25 * depth);

    const cx = midTop.x + (pelvisCenter.x - midTop.x) * nv;
    const cy = midTop.y + (crotchY - midTop.y) * nv;

    let px = cx + hipAxis.x * rowHalfW * tWrapped + hipYawSin * zEllip * rowHalfW * 0.14 * depth;
    let py = cy + hipAxis.y * rowHalfW * tWrapped;

    // Curved contoured waistband & cylindrical Z-dip across hips (23, 24), flattening cleanly to thigh seam
    const waistCurve = ((1 - t * t) * 0.65 + zEllip * 0.35 - t * t * 0.35) * waistHalfW * 0.12 * (0.45 + 0.55 * depth) * (1 - nv * nv * 0.90);
    px += hipDown.x * waistCurve;
    py += hipDown.y * waistCurve;
    return { x: px, y: py };
  };

  // 1. Curved Pelvis / Waistband block (v in [0.06, 0.37]) with 14 horizontal segments
  const pelvisRows = 7;
  const pelvisCols = 14;
  for (let r = 0; r < pelvisRows; r++) {
    const v0 = 0.06 + 0.31 * (r / pelvisRows);
    const v1 = 0.06 + 0.31 * ((r + 1) / pelvisRows);
    const b0 = sampleRowBounds(layout.fullRows, v0, sh, 0.24, 0.76);
    const b1 = sampleRowBounds(layout.fullRows, v1, sh, 0.24, 0.76);

    for (let c = 0; c < pelvisCols; c++) {
      const f0 = c / pelvisCols, f1 = (c + 1) / pelvisCols;
      const u00 = b0.minU + (b0.maxU - b0.minU) * f0, u10 = b0.minU + (b0.maxU - b0.minU) * f1;
      const u01 = b1.minU + (b1.maxU - b1.minU) * f0, u11 = b1.minU + (b1.maxU - b1.minU) * f1;

      const nv0 = (v0 - 0.06) / 0.31, nv1 = (v1 - 0.06) / 0.31;
      const p00 = mapPelvis(f0, nv0), p10 = mapPelvis(f1, nv0);
      const p01 = mapPelvis(f0, nv1), p11 = mapPelvis(f1, nv1);

      const s00 = { x: u00 * sw, y: v0 * sh }, s10 = { x: u10 * sw, y: v0 * sh };
      const s01 = { x: u01 * sw, y: v1 * sh }, s11 = { x: u11 * sw, y: v1 * sh };

      drawTexturedTriangle(fctx, shadedCanvas, s00, s10, s11, p00, p10, p11);
      drawTexturedTriangle(fctx, shadedCanvas, s00, s11, s01, p00, p11, p01);
    }
  }

  // 2. Two-segment articulated leg meshes smoothly overlapping pelvis at nv=0.90 and flowing into thighs & knees
  const renderLeg = (hipJoint, kneeJoint, ankleJoint, legRows, isLeftLeg) => {
    const pelvStart = isLeftLeg ? 0.0 : 0.48;
    const pelvEnd = isLeftLeg ? 0.52 : 1.0;
    const seamNv = 0.90;
    const pOuter = mapPelvis(isLeftLeg ? pelvStart : pelvEnd, seamNv);
    const pInner = mapPelvis(isLeftLeg ? pelvEnd : pelvStart, seamNv);
    const startCenter = { x: (pOuter.x + pInner.x) * 0.5, y: (pOuter.y + pInner.y) * 0.5 };
    const kneePt = { x: kneeJoint.x + offX, y: kneeJoint.y + offY };
    const anklePt = { x: ankleJoint.x + offX, y: ankleJoint.y + offY };

    const sKnee = 0.50;
    const sB0 = 0.34, sB1 = 0.68;
    const lerpPt = (a, b, t) => ({ x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t });
    const kP0 = lerpPt(startCenter, kneePt, sB0 / sKnee);
    const kP2 = lerpPt(kneePt, anklePt, (sB1 - sKnee) / (1 - sKnee));

    const segs = 12;
    const strips = 8;
    const baseHalfW = hipSpan * 0.34 * fitMult;
    const perp = (d) => ({ x: -d.y, y: d.x });

    const evalLegCenter = (s) => {
      if (s <= sB0) return { p: lerpPt(startCenter, kneePt, s / sKnee), d: unitVec(kneePt.x - startCenter.x, kneePt.y - startCenter.y, 0, 1) };
      if (s < sB1) {
        const lt = (s - sB0) / (sB1 - sB0);
        return { p: evalQuadBezier(kP0, kneePt, kP2, lt), d: evalQuadTangent(kP0, kneePt, kP2, lt) };
      }
      return { p: lerpPt(kneePt, anklePt, (s - sKnee) / (1 - sKnee)), d: unitVec(anklePt.x - kneePt.x, anklePt.y - kneePt.y, 0, 1) };
    };

    const evalLegVertex = (s, tCol, rRow, legCenter, hw) => {
      const n = perp(legCenter.d);
      const w = (tCol - 0.5) * 2;
      const zLeg = Math.sqrt(Math.max(0, 1 - w * w));
      const thighOuterArc = isLeftLeg ? Math.max(0, -w) : Math.max(0, w);
      const outerSwell = thighOuterArc * Math.sin(Math.min(1, s / 0.38) * Math.PI) * hipSpan * 0.022 * depth;
      let px = legCenter.p.x + n.x * w * hw + (isLeftLeg ? -outerSwell : outerSwell) + hipYawSin * (1 - w * w) * hw * 0.14 * depth;
      let py = legCenter.p.y + n.y * w * hw + zLeg * hw * 0.055 * depth;

      if (s < 0.34) {
        const pSeam = mapPelvis(pelvStart + (pelvEnd - pelvStart) * tCol, seamNv);
        const mix = Math.pow(1 - s / 0.34, 1.65);
        px = px * (1 - mix) + pSeam.x * mix;
        py = py * (1 - mix) + pSeam.y * mix;
      }
      return { x: px, y: py };
    };

    for (let i = 0; i < segs; i++) {
      const s0 = i / segs;
      const s1 = (i + 1) / segs;
      const v0 = 0.34 + 0.61 * s0;
      const v1 = 0.34 + 0.61 * s1;

      const c0 = evalLegCenter(s0), c1 = evalLegCenter(s1);
      const r0 = sampleRowBounds(legRows, v0, sh, isLeftLeg ? 0.20 : 0.52, isLeftLeg ? 0.48 : 0.80);
      const r1 = sampleRowBounds(legRows, v1, sh, isLeftLeg ? 0.20 : 0.52, isLeftLeg ? 0.48 : 0.80);

      const hw0 = baseHalfW * Math.max(0.55, Math.min(1.65, (r0.maxU - r0.minU) / 0.22));
      const hw1 = baseHalfW * Math.max(0.55, Math.min(1.65, (r1.maxU - r1.minU) / 0.22));

      for (let j = 0; j < strips; j++) {
        const t0 = j / strips, t1 = (j + 1) / strips;
        const p00 = evalLegVertex(s0, t0, r0, c0, hw0);
        const p10 = evalLegVertex(s0, t1, r0, c0, hw0);
        const p01 = evalLegVertex(s1, t0, r1, c1, hw1);
        const p11 = evalLegVertex(s1, t1, r1, c1, hw1);

        const sv00 = { x: (r0.minU + (r0.maxU - r0.minU) * t0) * sw, y: v0 * sh };
        const sv10 = { x: (r0.minU + (r0.maxU - r0.minU) * t1) * sw, y: v0 * sh };
        const sv01 = { x: (r1.minU + (r1.maxU - r1.minU) * t0) * sw, y: v1 * sh };
        const sv11 = { x: (r1.minU + (r1.maxU - r1.minU) * t1) * sw, y: v1 * sh };

        drawTexturedTriangle(fctx, shadedCanvas, sv00, sv10, sv11, p00, p10, p11);
        drawTexturedTriangle(fctx, shadedCanvas, sv00, sv11, sv01, p00, p11, p01);
      }
    }
  };

  renderLeg(lHip, lKnee, lAnkle, layout.leftLegRows, true);
  renderLeg(rHip, rKnee, rAnkle, layout.rightLegRows, false);
  compositeWithGracefulBottomFade(ctx, fctx, canvasH, opacity, !landmarks.anklesVisible);
}

// ==================== LADIES DRESSES BODICE + FLARED SKIRT MESH ====================

function draw3DArticulatedDressMesh(ctx, landmarks, garmentImg, meta, opts, canvasH) {
  const depth = Math.max(0.2, Math.min(1.6, opts.depth ?? 1.05));
  const opacity = Math.max(0.3, Math.min(1, opts.opacity ?? 1));
  const shadedCanvas = getShadedGarmentCanvas(garmentImg, meta, landmarks.bodyYawDeg || 0, depth, Boolean(opts.isBack));
  const sw = shadedCanvas.width;
  const sh = shadedCanvas.height;
  const layout = shadedCanvas._layout;

  // 1. Smooth Curved Sleeves underneath bodice seam if dress has Half or Full sleeves (Kurti / Midi Dress)
  const vWaist = 0.43;
  const geom = computeTorsoCorners(landmarks, shadedCanvas, meta, opts, vWaist);
  const bodiceOpts = getTorsoSurfaceOpts(meta, true);
  const sleeveType = inferSleeveType(meta);
  if (sleeveType !== "SLEEVELESS" && sleeveType !== "NONE") {
    const leftArmEl = geom.isImgLeftAnatomicalLeft ? landmarks.leftElbow : landmarks.rightElbow;
    const leftArmWr = geom.isImgLeftAnatomicalLeft ? landmarks.leftWrist : landmarks.rightWrist;
    const rightArmEl = geom.isImgLeftAnatomicalLeft ? landmarks.rightElbow : landmarks.leftElbow;
    const rightArmWr = geom.isImgLeftAnatomicalLeft ? landmarks.rightWrist : landmarks.leftWrist;

    const leftChain = computeArmChain(geom.imgShoulders[0], leftArmEl, leftArmWr, true, landmarks.shoulderWidthPx, geom.torsoDrop, sleeveType);
    const rightChain = computeArmChain(geom.imgShoulders[1], rightArmEl, rightArmWr, false, landmarks.shoulderWidthPx, geom.torsoDrop, sleeveType);

    const bSpan = Math.max(0.18, vWaist - geom.collarRatio);
    const lMaxV = layout.leftTube ? layout.leftTube.rootMaxV : 0.32;
    const rMaxV = layout.rightTube ? layout.rightTube.rootMaxV : 0.32;
    const pitFracL = Math.max(0.32, Math.min(0.65, (lMaxV - geom.collarRatio) / bSpan));
    const pitFracR = Math.max(0.32, Math.min(0.65, (rMaxV - geom.collarRatio) / bSpan));

    const pitL = evalTorsoSurfacePoint(geom, 0, pitFracL, bodiceOpts);
    const pitR = evalTorsoSurfacePoint(geom, 1, pitFracR, bodiceOpts);

    drawCurvedSleeveMesh(ctx, shadedCanvas, layout.leftTube, geom.topL, pitL, geom.imgShoulders[0], leftChain, true, landmarks, geom.fitMult, opacity);
    drawCurvedSleeveMesh(ctx, shadedCanvas, layout.rightTube, geom.topR, pitR, geom.imgShoulders[1], rightChain, false, landmarks, geom.fitMult, opacity);
  }

  // 2. Fit Sculpted Bodice to Shoulders (11, 12) and Cinched Waist
  const vTopDress = Math.max(0.06, geom.collarRatio);
  const vDressShL = layout.leftTube ? Math.max(vTopDress, layout.leftTube.rootMinV) : Math.max(vTopDress, 0.14);
  const vDressShR = layout.rightTube ? Math.max(vTopDress, layout.rightTube.rootMinV) : Math.max(vTopDress, 0.14);
  drawTorsoCoreMesh(ctx, shadedCanvas, geom, vTopDress, vWaist, opacity, vDressShL, vDressShR, bodiceOpts);

  // 3. Organically Flared Hip & Skirt Mesh starting seamlessly along bodice waist spline
  const vHem = meta.garmentLength === "MAXI" ? 0.96 : meta.garmentLength === "KNEE" ? 0.84 : 0.89;
  const uLeft = 0.5 - geom.spanRatio * 0.5;
  const skirtRows = layout.coreRows || layout.fullRows;
  const bWaist = sampleRowBounds(skirtRows, vWaist, sh, 0.28, 0.72);
  const fWaistL = Math.max(0.03, Math.min(0.36, (bWaist.minU - uLeft) / geom.spanRatio));
  const fWaistR = Math.min(0.97, Math.max(0.64, (bWaist.maxU - uLeft) / geom.spanRatio));
  const waistLeftPt = evalTorsoSurfacePoint(geom, fWaistL, 1.0, bodiceOpts);
  const waistRightPt = evalTorsoSurfacePoint(geom, fWaistR, 1.0, bodiceOpts);
  const waistMidPt = evalTorsoSurfacePoint(geom, (fWaistL + fWaistR) * 0.5, 1.0, bodiceOpts);
  const waistSpanW = Math.max(24, Math.hypot(waistRightPt.x - waistLeftPt.x, waistRightPt.y - waistLeftPt.y));

  let hemCenter;
  if (meta.garmentLength === "MAXI") {
    hemCenter = { x: landmarks.ankleMid.x + (opts.offsetX || 0) * landmarks.shoulderWidthPx, y: landmarks.ankleMid.y };
  } else if (meta.garmentLength === "KNEE") {
    hemCenter = { x: landmarks.kneeMid.x + (opts.offsetX || 0) * landmarks.shoulderWidthPx, y: landmarks.kneeMid.y };
  } else {
    hemCenter = {
      x: landmarks.kneeMid.x * 0.72 + landmarks.ankleMid.x * 0.28 + (opts.offsetX || 0) * landmarks.shoulderWidthPx,
      y: landmarks.kneeMid.y * 0.72 + landmarks.ankleMid.y * 0.28
    };
  }
  const kneeCtrl = {
    x: waistMidPt.x * 0.45 + landmarks.kneeMid.x * 0.55 + (opts.offsetX || 0) * landmarks.shoulderWidthPx,
    y: waistMidPt.y * 0.45 + landmarks.kneeMid.y * 0.55
  };

  const rows = 14;
  const cols = 14;
  const rawFlare = meta.garmentLength === "MAXI" ? 1.62 : meta.garmentLength === "KNEE" ? 1.30 : 1.56;
  const hipYawSin = geom.hipYawSin ?? geom.yawSin;

  const evalSkirtPt = (f, s) => {
    const fBodice = fWaistL + (fWaistR - fWaistL) * f;
    const wPt = evalTorsoSurfacePoint(geom, fBodice, 1.0, bodiceOpts);
    const dxW = wPt.x - waistMidPt.x;
    const dyW = wPt.y - waistMidPt.y;

    const smoothS = s * s * (3 - 2 * s);
    // C1-smooth hip bloom cresting over hips (23, 24) before sweeping into skirt flare
    const hipRound = Math.pow(Math.sin(Math.min(1, s / 0.54) * Math.PI), 1.8) * (meta.garmentLength === "KNEE" ? 0.08 : 0.13);
    const widthMult = 1 + (rawFlare - 1) * (0.68 * smoothS + 0.32 * Math.pow(s, 1.35)) + hipRound;

    const cS = evalQuadBezier(waistMidPt, kneeCtrl, hemCenter, s);
    const t = (f - 0.5) * 2;
    const zEllip = Math.sqrt(Math.max(0, 1 - t * t));
    const hemDropCurve = ((1 - t * t) * 0.65 + zEllip * 0.35 - t * t * 0.28) * waistSpanW * 0.055 * (0.45 + 0.55 * depth) * smoothS;
    const yawShiftX = hipYawSin * zEllip * waistSpanW * 0.058 * depth * smoothS;

    return {
      x: cS.x + dxW * widthMult + yawShiftX,
      y: cS.y + dyW * widthMult * (1 - smoothS * 0.72) + hemDropCurve
    };
  };

  const fctx = getFadeScratch(ctx.canvas.width, ctx.canvas.height);
  for (let r = 0; r < rows; r++) {
    const s0 = r / rows;
    const s1 = (r + 1) / rows;
    const v0 = vWaist + (vHem - vWaist) * s0;
    const v1 = vWaist + (vHem - vWaist) * s1;

    const b0 = sampleRowBounds(skirtRows, v0, sh, 0.20, 0.80);
    const b1 = sampleRowBounds(skirtRows, v1, sh, 0.20, 0.80);

    for (let c = 0; c < cols; c++) {
      const f0 = c / cols, f1 = (c + 1) / cols;
      const p00 = evalSkirtPt(f0, s0);
      const p10 = evalSkirtPt(f1, s0);
      const p01 = evalSkirtPt(f0, s1);
      const p11 = evalSkirtPt(f1, s1);

      const s00 = { x: (b0.minU + (b0.maxU - b0.minU) * f0) * sw, y: v0 * sh };
      const s10 = { x: (b0.minU + (b0.maxU - b0.minU) * f1) * sw, y: v0 * sh };
      const s01 = { x: (b1.minU + (b1.maxU - b1.minU) * f0) * sw, y: v1 * sh };
      const s11 = { x: (b1.minU + (b1.maxU - b1.minU) * f1) * sw, y: v1 * sh };

      drawTexturedTriangle(fctx, shadedCanvas, s00, s10, s11, p00, p10, p11);
      drawTexturedTriangle(fctx, shadedCanvas, s00, s11, s01, p00, p11, p01);
    }
  }
  const skirtNeedsFade = !landmarks.anklesVisible && hemCenter.y > canvasH * 0.84;
  compositeWithGracefulBottomFade(ctx, fctx, canvasH, opacity, skirtNeedsFade);
}

function drawTexturedTriangle(ctx, img, s0, s1, s2, d0, d1, d2) {
  const denom = s0.x * (s1.y - s2.y) - s0.y * (s1.x - s2.x) + (s1.x * s2.y - s2.x * s1.y);
  if (Math.abs(denom) < 1e-4) return;

  const a = (d0.x * (s1.y - s2.y) - s0.y * (d1.x - d2.x) + (d1.x * s2.y - d2.x * s1.y)) / denom;
  const b = (d0.y * (s1.y - s2.y) - s0.y * (d1.y - d2.y) + (d1.y * s2.y - d2.y * s1.y)) / denom;
  const c = (s0.x * (d1.x - d2.x) - d0.x * (s1.x - s2.x) + (s1.x * d2.x - s2.x * d1.x)) / denom;
  const d = (s0.x * (d1.y - d2.y) - d0.y * (s1.x - s2.x) + (s1.x * d2.y - s2.x * d1.y)) / denom;
  const e = (s0.x * (s1.y * d2.x - s2.y * d1.x) - s0.y * (s1.x * d2.x - s2.x * d1.x) + d0.x * (s1.x * s2.y - s2.x * s1.y)) / denom;
  const f = (s0.x * (s1.y * d2.y - s2.y * d1.y) - s0.y * (s1.x * d2.y - s2.x * d1.y) + d0.y * (s1.x * s2.y - s2.x * s1.y)) / denom;

  const cx = (d0.x + d1.x + d2.x) / 3;
  const cy = (d0.y + d1.y + d2.y) / 3;
  const pad = (p) => {
    const dx = p.x - cx, dy = p.y - cy;
    const len = Math.hypot(dx, dy) || 1;
    return { x: p.x + (dx / len) * 0.85, y: p.y + (dy / len) * 0.85 };
  };
  const q0 = pad(d0), q1 = pad(d1), q2 = pad(d2);

  ctx.save();
  ctx.beginPath();
  ctx.moveTo(q0.x, q0.y);
  ctx.lineTo(q1.x, q1.y);
  ctx.lineTo(q2.x, q2.y);
  ctx.closePath();
  ctx.clip();
  ctx.transform(a, b, c, d, e, f);
  ctx.drawImage(img, 0, 0);
  ctx.restore();
}

function drawPoseSkeleton(ctx, pose, canvasW, canvasH = 9999) {
  const ls = pose.leftShoulder, rs = pose.rightShoulder;
  const lh = pose.leftHip, rh = pose.rightHip;
  const neck = pose.neckPosition, sMid = pose.shoulderMid;

  ctx.save();
  ctx.lineWidth = Math.max(2, canvasW / 240);

  const line = (a, b, color) => {
    ctx.strokeStyle = color;
    ctx.beginPath();
    ctx.moveTo(a.x, a.y);
    ctx.lineTo(b.x, b.y);
    ctx.stroke();
  };
  const joint = (p, fill, r = 5) => {
    ctx.fillStyle = "#ffffff";
    ctx.beginPath();
    ctx.arc(p.x, p.y, r + 2, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = fill;
    ctx.beginPath();
    ctx.arc(p.x, p.y, r, 0, Math.PI * 2);
    ctx.fill();
  };

  line(rs, ls, "#0284c7");
  line(ls, lh, "#7c3aed");
  line(rs, rh, "#7c3aed");
  line(rh, lh, "#7c3aed");
  line(sMid, neck, "#ec4899");

  if (pose.leftElbow && pose.leftElbow.confidence >= 0.16) {
    line(ls, pose.leftElbow, "#0284c7");
    joint(pose.leftElbow, "#0284c7", 4);
    if (pose.leftWrist && pose.leftWrist.confidence >= 0.16) {
      line(pose.leftElbow, pose.leftWrist, "#ec4899");
      joint(pose.leftWrist, "#ec4899", 5);
    }
  }
  if (pose.rightElbow && pose.rightElbow.confidence >= 0.16) {
    line(rs, pose.rightElbow, "#0284c7");
    joint(pose.rightElbow, "#0284c7", 4);
    if (pose.rightWrist && pose.rightWrist.confidence >= 0.16) {
      line(pose.rightElbow, pose.rightWrist, "#ec4899");
      joint(pose.rightWrist, "#ec4899", 5);
    }
  }

  // Lower-body leg tracking (Hips 23/24 -> Knees 25/26 -> Ankles 27/28)
  if (pose.kneesVisible && pose.leftKnee && pose.rightKnee) {
    line(lh, pose.leftKnee, "#7c3aed");
    line(rh, pose.rightKnee, "#7c3aed");
    joint(pose.leftKnee, "#7c3aed", 4);
    joint(pose.rightKnee, "#7c3aed", 4);
    if (pose.anklesVisible && pose.leftAnkle && pose.rightAnkle && pose.leftAnkle.y <= canvasH && pose.rightAnkle.y <= canvasH) {
      line(pose.leftKnee, pose.leftAnkle, "#0284c7");
      line(pose.rightKnee, pose.rightAnkle, "#0284c7");
      joint(pose.leftAnkle, "#0284c7", 4);
      joint(pose.rightAnkle, "#0284c7", 4);
    }
  }

  joint(ls, "#0284c7");
  joint(rs, "#0284c7");
  joint(lh, "#7c3aed");
  joint(rh, "#7c3aed");
  joint(neck, "#ec4899", 6);

  const labelText = `W: ${Math.round(pose.shoulderWidthPx)}px  [${pose.backFacing ? "BACK" : "FRONT"}]  Size: ${pose.recommendedSize}`;
  const lx = Math.max(10, Math.min(canvasW - 220, sMid.x - 95));
  const ly = Math.max(22, neck.y - 16);
  ctx.font = "bold 12px Segoe UI, sans-serif";
  const tw = ctx.measureText(labelText).width;
  ctx.fillStyle = "rgba(15, 23, 42, 0.85)";
  ctx.fillRect(lx - 6, ly - 14, tw + 12, 20);
  ctx.fillStyle = "#ffffff";
  ctx.fillText(labelText, lx, ly);
  ctx.restore();
}

// ==================== INTERACTIVE 3D FRONT & BACK GARMENT MESH VIEWER ====================

export class Garment3DMeshViewer {
  constructor(canvas) {
    this.canvas = canvas;
    this.ctx = canvas.getContext("2d");
    this.meta = null;
    this.frontImg = null;
    this.backImg = null;
    this.widthScale = 1.0;
    this.depthScale = 1.05;
    this.rotY = 0.25;
    this.rotX = 0.06;
    this.rotZ = 0;
    this.dragging = false;
    this.lastX = 0;
    this.lastY = 0;
    this.bindInput();
    this.render();
  }

  bindInput() {
    this.canvas.addEventListener("pointerdown", (e) => {
      this.dragging = true;
      this.lastX = e.clientX;
      this.lastY = e.clientY;
      this.canvas.setPointerCapture?.(e.pointerId);
    });
    window.addEventListener("pointermove", (e) => {
      if (!this.dragging) return;
      const dx = e.clientX - this.lastX;
      const dy = e.clientY - this.lastY;
      this.lastX = e.clientX;
      this.lastY = e.clientY;
      this.rotY += dx * 0.016;
      this.rotX = Math.max(-0.75, Math.min(0.75, this.rotX - dy * 0.012));
      this.render();
    });
    window.addEventListener("pointerup", () => {
      this.dragging = false;
    });
  }

  setGarment(meta, frontImg, backImg) {
    this.meta = meta || null;
    this.frontImg = frontImg;
    this.backImg = backImg || frontImg;
    this.render();
  }

  setGarmentImages(frontImg, backImg) {
    this.frontImg = frontImg;
    this.backImg = backImg || frontImg;
    this.render();
  }

  setGarmentImage(img) {
    this.setGarmentImages(img, img);
  }

  setTuning({ widthScale, depthScale } = {}) {
    if (typeof widthScale === "number" && !Number.isNaN(widthScale)) {
      this.widthScale = Math.max(0.7, Math.min(1.4, widthScale));
    }
    if (typeof depthScale === "number" && !Number.isNaN(depthScale)) {
      this.depthScale = Math.max(0.2, Math.min(1.6, depthScale));
    }
    this.render();
  }

  flip180() {
    this.rotY += Math.PI;
    this.render();
  }

  reset() {
    this.rotY = 0.25;
    this.rotX = 0.06;
    this.rotZ = 0;
    this.render();
  }

  syncWithPose(pose) {
    if (!pose || this.dragging) return;
    const baseYaw = pose.backFacing ? Math.PI : 0;
    this.rotY = baseYaw + (-pose.bodyYawDeg * Math.PI) / 180;
    this.rotZ = (pose.shoulderAngleDeg * 0.65 * Math.PI) / 180;
    this.rotX = 0.06 + (pose.bodyPitchDeg * 0.4 * Math.PI) / 180;
    this.render();
  }

  render() {
    const w = this.canvas.width;
    const h = this.canvas.height;
    const ctx = this.ctx;
    ctx.fillStyle = "#eef2ff";
    ctx.fillRect(0, 0, w, h);

    if (!this.frontImg) {
      ctx.fillStyle = "#475569";
      ctx.font = "12px Segoe UI, sans-serif";
      ctx.fillText("Select a garment to inspect 3D Front & Back", 12, h / 2);
      return;
    }

    const type = this.meta?.type || "TSHIRT";
    const cols = 12;
    const rows = 14;
    const baseW = type === "TROUSERS" ? 132 : type === "DRESS" ? 142 : 145;
    const meshW = baseW * this.widthScale;
    const meshH = type === "DRESS" ? 186 : type === "TROUSERS" ? 182 : 170;
    const fov = 360;

    const project = (u, v, front) => {
      const t = (u - 0.5) * 2;
      let waistScale = 1.0;
      let hemDipY = 0;
      let zCurve = 0;

      if (type === "TROUSERS") {
        const legDepth = v > 0.36
          ? Math.abs(Math.sin(t * Math.PI)) * 0.85 + 0.15
          : Math.sqrt(Math.max(0, 1 - Math.pow((u - 0.5) / 0.46, 2)));
        const hipCurve = v <= 0.38 ? 1 + Math.sin((v / 0.38) * Math.PI * 0.85) * 0.05 : 1;
        waistScale = hipCurve;
        hemDipY = (1 - t * t * 1.25) * 4 * (1 - Math.min(1, v / 0.45)) * this.depthScale;
        zCurve = legDepth * 24 * this.depthScale;
      } else if (type === "DRESS") {
        const cyl = Math.sqrt(Math.max(0, 1 - Math.pow((u - 0.5) / 0.48, 2)));
        const waistPinch = v > 0.42 ? 1.0 + 0.14 * Math.sin(u * Math.PI * 5) : 0.92;
        const vProf = 0.65 + 0.35 * Math.sin(v * Math.PI);
        waistScale = 1 - 0.06 * Math.exp(-Math.pow((v - 0.42) / 0.16, 2));
        hemDipY = (1 - t * t * 1.2) * 5 * Math.max(0, (v - 0.55) / 0.45) * this.depthScale;
        zCurve = cyl * waistPinch * 28 * vProf * this.depthScale;
      } else {
        const normChest = (u - 0.5) / 0.48;
        const cyl = Math.sqrt(Math.max(0, 1 - normChest * normChest));
        const vProf = 0.72 + 0.28 * Math.sin(v * Math.PI);
        const waistBell = Math.exp(-Math.pow((v - 0.58) / 0.20, 2));
        const hipSwell = Math.sin(Math.max(0, (v - 0.64) / 0.36) * Math.PI * 0.58);
        waistScale = 1 - 0.045 * waistBell + 0.035 * hipSwell;
        hemDipY = (1 - t * t * 1.35) * 6.5 * Math.pow(Math.max(0, (v - 0.35) / 0.65), 1.4) * this.depthScale;
        zCurve = cyl * 28 * vProf * this.depthScale;
      }

      const x0 = (u - 0.5) * meshW * waistScale;
      const y0 = (v - 0.5) * meshH + hemDipY;
      const z0 = (front ? -1 : 1) * zCurve * (front ? 1 : 0.90);

      const cz = Math.cos(this.rotZ), sz = Math.sin(this.rotZ);
      const x1 = x0 * cz - y0 * sz;
      const y1 = x0 * sz + y0 * cz;

      const cx = Math.cos(this.rotX), sx = Math.sin(this.rotX);
      const y2 = y1 * cx - z0 * sx;
      const z2 = y1 * sx + z0 * cx;

      const cy = Math.cos(this.rotY), sy = Math.sin(this.rotY);
      const x3 = x1 * cy + z2 * sy;
      const z3 = -x1 * sy + z2 * cy;

      const scale = fov / (fov + z3 + 95);
      return {
        x: w / 2 + x3 * scale,
        y: h / 2 + y2 * scale,
        z: z3,
        u: front ? u : 1 - u,
        v
      };
    };

    const quads = [];
    for (const front of [false, true]) {
      const tex = front ? this.frontImg : (this.backImg || this.frontImg);
      for (let r = 0; r < rows; r++) {
        const v0 = r / rows, v1 = (r + 1) / rows;
        for (let c = 0; c < cols; c++) {
          const u0 = c / cols, u1 = (c + 1) / cols;
          const p00 = project(u0, v0, front);
          const p10 = project(u1, v0, front);
          const p01 = project(u0, v1, front);
          const p11 = project(u1, v1, front);

          const cross = (p10.x - p00.x) * (p01.y - p00.y) - (p10.y - p00.y) * (p01.x - p00.x);
          const visible = front ? cross >= 0 : cross <= 0;
          if (!visible) continue;

          const avgZ = (p00.z + p10.z + p01.z + p11.z) / 4;
          quads.push({ p00, p10, p01, p11, avgZ, tex });
        }
      }
    }

    quads.sort((a, b) => b.avgZ - a.avgZ);

    for (const q of quads) {
      const iw = q.tex.width;
      const ih = q.tex.height;
      const s00 = { x: q.p00.u * iw, y: q.p00.v * ih };
      const s10 = { x: q.p10.u * iw, y: q.p10.v * ih };
      const s01 = { x: q.p01.u * iw, y: q.p01.v * ih };
      const s11 = { x: q.p11.u * iw, y: q.p11.v * ih };
      drawTexturedTriangle(ctx, q.tex, s00, s10, s11, q.p00, q.p10, q.p11);
      drawTexturedTriangle(ctx, q.tex, s00, s11, s01, q.p00, q.p11, q.p01);
    }

    const normRot = (((this.rotY * 180) / Math.PI) % 360 + 360) % 360;
    const isViewingBack = normRot > 90 && normRot < 270;
    ctx.fillStyle = "rgba(15, 23, 42, 0.78)";
    ctx.fillRect(8, 8, 92, 22);
    ctx.fillStyle = "#ffffff";
    ctx.font = "bold 11px Segoe UI, sans-serif";
    ctx.fillText(isViewingBack ? "3D BACK VIEW" : "3D FRONT VIEW", 14, 23);
  }
}
