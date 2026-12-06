// Browser AI Pose Detection (MediaPipe PoseLandmarker + Contour Fallback)
// + 3D Articulated Cloth Mesh Overlay (with Full Arm/Hand Tracking & Back View)
// + Interactive 3D Front/Back Garment Mesh Viewer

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
    const pt = (idx) => {
      const m = lms[idx];
      if (!m) return null;
      const vis = m.visibility ?? m.presence ?? 0.9;
      return {
        x: Math.max(0, Math.min(width - 1, m.x * width)),
        y: Math.max(0, Math.min(height - 1, m.y * height)),
        z: m.z || 0,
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

    if (!leftShoulder || !rightShoulder || leftShoulder.confidence < 0.22 || rightShoulder.confidence < 0.22) {
      return null;
    }
    const shWidth = Math.hypot(leftShoulder.x - rightShoulder.x, leftShoulder.y - rightShoulder.y);
    if (shWidth < width * 0.08) return null;

    let hipsEstimated = false;
    if (!leftHip || !rightHip || leftHip.confidence < 0.22 || rightHip.confidence < 0.22) {
      hipsEstimated = true;
      const sMidX = (leftShoulder.x + rightShoulder.x) / 2;
      const sMidY = (leftShoulder.y + rightShoulder.y) / 2;
      const estTorso = Math.max(shWidth * 0.95, Math.min(height - sMidY - 8, shWidth * 1.42));
      const hipY = Math.min(height - 4, sMidY + estTorso);
      const halfHip = shWidth * 0.42;
      const lSign = leftShoulder.x >= rightShoulder.x ? 1 : -1;
      leftHip = { x: sMidX + lSign * halfHip, y: hipY, z: 0, confidence: 0.55 };
      rightHip = { x: sMidX - lSign * halfHip, y: hipY, z: 0, confidence: 0.55 };
    }

    const sMidX = (leftShoulder.x + rightShoulder.x) / 2;
    const sMidY = (leftShoulder.y + rightShoulder.y) / 2;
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
      leftHip, rightHip, neckPosition,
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
    const hipY = Math.min(height - 6, shoulderY + halfSh * 2 * 1.28);
    const halfHip = halfSh * 0.84;

    return buildPoseMetrics({
      nose: { x: cx, y: noseY, z: 0, confidence: 0.62 },
      leftEar: null, rightEar: null,
      leftShoulder: { x: cx + halfSh, y: shoulderY, z: 0, confidence: 0.65 },
      rightShoulder: { x: cx - halfSh, y: shoulderY, z: 0, confidence: 0.65 },
      leftElbow: null, rightElbow: null, leftWrist: null, rightWrist: null,
      leftHand: null, rightHand: null,
      leftHip: { x: cx + halfHip, y: hipY, z: 0, confidence: 0.55 },
      rightHip: { x: cx - halfHip, y: hipY, z: 0, confidence: 0.55 },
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
  const zDiffBias = ((p.leftShoulder.z || 0) - (p.rightShoulder.z || 0)) * 0.8;
  const yawNorm = Math.max(-1, Math.min(1, noseOffset * 1.15 + earBias + zDiffBias));
  const bodyYawDeg = yawNorm * 38;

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
    shoulderWidthPx: shWidth,
    torsoHeightPx: torsoHeight,
    hipWidthPx: hipWidth,
    shoulderAngleDeg,
    bodyYawDeg,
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
    // Adaptive velocity boost: track fast hand/arm lifts immediately without lag
    const alpha = dist > 14 ? Math.min(0.92, defaultAlpha + 0.24) : defaultAlpha;
    return {
      x: a.x * (1 - alpha) + b.x * alpha,
      y: a.y * (1 - alpha) + b.y * alpha,
      z: (a.z || 0) * (1 - alpha) + (b.z || 0) * alpha,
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
    neckPosition: lerpPt(prev.neckPosition, curr.neckPosition, baseAlpha),
    width: curr.width,
    height: curr.height,
    hipsEstimated: curr.hipsEstimated,
    backFacing: curr.backFacing,
    detectionMethod: curr.detectionMethod
  });
}

// ==================== 3D ARTICULATED CLOTH MESH RENDERER ====================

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
  const halfCore = Math.max(0.28, (garmentMeta.shoulderSpanRatio || 0.54) * 0.62);
  const lx = 0.16, ly = -0.24, lz = 0.957;

  for (let y = 0; y < h; y++) {
    const v = y / h;
    const ny = (v - 0.36) * 0.34 * depthIntensity;
    const hemDrop = v > 0.78 ? 1 - (v - 0.78) * 0.25 * depthIntensity : 1;
    for (let x = 0; x < w; x++) {
      const idx = (y * w + x) * 4;
      if (d[idx + 3] === 0) continue;
      const u = x / w;
      const t = Math.max(-1, Math.min(1, (u - 0.5) / halfCore));
      const nx = Math.max(-0.92, Math.min(0.92, t * 0.70 * depthIntensity - yawSin * 0.36));
      const nz = Math.sqrt(Math.max(0.12, 1 - nx * nx - ny * ny));
      const ndotl = Math.max(0, nx * lx + ny * ly + nz * lz);
      const fold = Math.sin(u * 22) * 0.018 * depthIntensity;
      const shade = Math.max(0.72, Math.min(1.10, (0.75 + 0.33 * ndotl + fold) * hemDrop));

      d[idx] = Math.min(255, Math.round(d[idx] * shade));
      d[idx + 1] = Math.min(255, Math.round(d[idx + 1] * shade));
      d[idx + 2] = Math.min(255, Math.round(d[idx + 2] * shade));
    }
  }
  ctx.putImageData(imgData, 0, 0);

  if (shadedBufferCache.size > 60) shadedBufferCache.clear();
  shadedBufferCache.set(key, off);
  return off;
}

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

  if (garmentImg && garmentMeta && landmarks && garmentMeta.type !== "TROUSERS") {
    if (opts.mode3D) {
      draw3DArticulatedClothMesh(ctx, landmarks, garmentImg, garmentMeta, opts);
    } else {
      draw2DAffineCloth(ctx, landmarks, garmentImg, garmentMeta, opts);
    }
  }

  if (opts.showLandmarks && landmarks) {
    drawPoseSkeleton(ctx, landmarks, w);
  }
}

function draw2DAffineCloth(ctx, landmarks, garmentImg, meta, opts) {
  const fitMult = meta.fitDefault * (opts.scale || 1);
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

function computeArmDeltaRad(shoulder, elbow, wrist, imageLeftSide, isLongSleeve) {
  if (!elbow || elbow.confidence < 0.16) return { upperRad: 0, forearmRad: 0 };
  const target = isLongSleeve && wrist && wrist.confidence >= 0.16
    ? { x: elbow.x * 0.55 + wrist.x * 0.45, y: elbow.y * 0.55 + wrist.y * 0.45 }
    : elbow;

  const dx = target.x - shoulder.x;
  const dy = target.y - shoulder.y;
  if (Math.hypot(dx, dy) < 14) return { upperRad: 0, forearmRad: 0 };

  const upperDeg = (Math.atan2(elbow.y - shoulder.y, elbow.x - shoulder.x) * 180) / Math.PI;
  const blendDeg = (Math.atan2(dy, dx) * 180) / Math.PI;
  const restDeg = imageLeftSide ? 108 : 72;

  const wrap = (deg) => {
    let d = deg - restDeg;
    while (d > 180) d -= 360;
    while (d < -180) d += 360;
    return Math.max(-132, Math.min(132, d));
  };

  return {
    upperRad: (wrap(upperDeg) * Math.PI) / 180,
    forearmRad: (wrap(blendDeg) * Math.PI) / 180
  };
}

function draw3DArticulatedClothMesh(ctx, landmarks, garmentImg, meta, opts) {
  const depth = Math.max(0.2, Math.min(1.6, opts.depth ?? 1.05));
  const isBack = Boolean(opts.isBack);
  const shadedCanvas = getShadedGarmentCanvas(garmentImg, meta, landmarks.bodyYawDeg || 0, depth, isBack);
  const sw = shadedCanvas.width;
  const sh = shadedCanvas.height;

  const spanRatio = Math.max(0.25, meta.shoulderSpanRatio || 0.54);
  const collarRatio = Math.max(0.03, Math.min(0.30, meta.collarRatio || 0.11));
  const fitMult = (meta.fitDefault || 1) * (opts.scale || 1);
  const isLongSleeve = meta.type !== "TSHIRT";

  const isImgLeftAnatomicalLeft = landmarks.leftShoulder.x <= landmarks.rightShoulder.x;
  const imgShoulders = isImgLeftAnatomicalLeft
    ? [landmarks.leftShoulder, landmarks.rightShoulder]
    : [landmarks.rightShoulder, landmarks.leftShoulder];
  const imgHips = landmarks.rightHip.x <= landmarks.leftHip.x
    ? [landmarks.rightHip, landmarks.leftHip]
    : [landmarks.leftHip, landmarks.rightHip];

  const leftArmEl = isImgLeftAnatomicalLeft ? landmarks.leftElbow : landmarks.rightElbow;
  const leftArmWr = isImgLeftAnatomicalLeft ? landmarks.leftWrist : landmarks.rightWrist;
  const rightArmEl = isImgLeftAnatomicalLeft ? landmarks.rightElbow : landmarks.leftElbow;
  const rightArmWr = isImgLeftAnatomicalLeft ? landmarks.rightWrist : landmarks.leftWrist;

  const leftArmAngles = computeArmDeltaRad(imgShoulders[0], leftArmEl, leftArmWr, true, isLongSleeve);
  const rightArmAngles = computeArmDeltaRad(imgShoulders[1], rightArmEl, rightArmWr, false, isLongSleeve);

  const anchorX = (landmarks.neckPosition.x * 0.65 + landmarks.shoulderMid.x * 0.35) + (opts.offsetX || 0) * landmarks.shoulderWidthPx;
  const anchorY = (landmarks.neckPosition.y * 0.88 + landmarks.shoulderMid.y * 0.12) + (opts.offsetY || 0) * landmarks.torsoHeightPx;
  const shiftX = anchorX - landmarks.shoulderMid.x;
  const shiftY = anchorY - landmarks.shoulderMid.y;

  const yawRad = ((landmarks.bodyYawDeg || 0) * Math.PI) / 180;
  const yawSin = Math.sin(yawRad);
  const widthExpand = 1.24 * fitMult;
  const nearScaleL = 1 - 0.08 * yawSin * depth;
  const nearScaleR = 1 + 0.08 * yawSin * depth;

  const expand = (mid, pt, sx, ox, oy, pScale) => ({
    x: mid.x + (pt.x - mid.x) * sx * pScale + ox,
    y: mid.y + (pt.y - mid.y) * pScale + oy
  });

  const naturalH = ((landmarks.shoulderWidthPx * widthExpand) / spanRatio) * (sh / Math.max(1, sw));
  const torsoDrop = Math.max(landmarks.torsoHeightPx * 1.10, naturalH * (0.90 - collarRatio));
  const hipExpand = Math.max(widthExpand * 0.92, (landmarks.shoulderWidthPx * widthExpand * 0.86) / Math.max(20, landmarks.hipWidthPx));

  let topL = expand(landmarks.shoulderMid, imgShoulders[0], widthExpand, shiftX, shiftY, nearScaleL);
  let topR = expand(landmarks.shoulderMid, imgShoulders[1], widthExpand, shiftX, shiftY, nearScaleR);
  let botL = expand(landmarks.hipMid, imgHips[0], hipExpand, shiftX, shiftY + (torsoDrop - landmarks.torsoHeightPx) * 0.82, nearScaleL);
  let botR = expand(landmarks.hipMid, imgHips[1], hipExpand, shiftX, shiftY + (torsoDrop - landmarks.torsoHeightPx) * 0.82, nearScaleR);

  if (Math.abs(opts.tiltDeg || 0) > 0.05) {
    const rad = (opts.tiltDeg * Math.PI) / 180;
    const rot = (pt) => {
      const dx = pt.x - anchorX, dy = pt.y - anchorY;
      return { x: anchorX + dx * Math.cos(rad) - dy * Math.sin(rad), y: anchorY + dx * Math.sin(rad) + dy * Math.cos(rad) };
    };
    topL = rot(topL); topR = rot(topR); botL = rot(botL); botR = rot(botR);
  }

  const uLeft = 0.5 - spanRatio * 0.5;
  const uRight = 0.5 + spanRatio * 0.5;
  const vTop = collarRatio;
  const vBot = 0.90;

  const mapUV = (u, v) => {
    const nu = (u - uLeft) / (uRight - uLeft);
    const nv = (v - vTop) / (vBot - vTop);
    const topX = topL.x + (topR.x - topL.x) * nu;
    const topY = topL.y + (topR.y - topL.y) * nu;
    const botX = botL.x + (botR.x - botL.x) * nu;
    const botY = botL.y + (botR.y - botL.y) * nu;
    let x = topX + (botX - topX) * nv;
    let y = topY + (botY - topY) * nv;

    // 3D cylindrical torso bulge along Z/Y & subtle yaw compression
    const halfCore = spanRatio * 0.53;
    const du = u - 0.5;
    if (Math.abs(du) <= halfCore) {
      const t = du / halfCore;
      const zBulge = Math.sqrt(Math.max(0, 1 - t * t));
      const chestWave = Math.sin(Math.min(1, Math.max(0, (v - collarRatio) / 0.78)) * Math.PI);
      y -= zBulge * chestWave * torsoDrop * 0.032 * depth;
      x += yawSin * (1 - t * t) * landmarks.shoulderWidthPx * 0.05 * depth;
    } else if (u < uLeft) {
      // Articulated Left Sleeve following user's raised arm & forearm
      const reach = Math.min(1, (uLeft - u) / Math.max(0.18, uLeft));
      const ang = reach < 0.55
        ? leftArmAngles.upperRad * (reach / 0.55)
        : leftArmAngles.upperRad + (leftArmAngles.forearmRad - leftArmAngles.upperRad) * ((reach - 0.55) / 0.45);
      const dx = x - topL.x;
      const dy = y - topL.y;
      x = topL.x + dx * Math.cos(ang) - dy * Math.sin(ang);
      y = topL.y + dx * Math.sin(ang) + dy * Math.cos(ang);
    } else if (u > uRight) {
      // Articulated Right Sleeve following user's raised arm & forearm
      const reach = Math.min(1, (u - uRight) / Math.max(0.18, 1 - uRight));
      const ang = reach < 0.55
        ? rightArmAngles.upperRad * (reach / 0.55)
        : rightArmAngles.upperRad + (rightArmAngles.forearmRad - rightArmAngles.upperRad) * ((reach - 0.55) / 0.45);
      const dx = x - topR.x;
      const dy = y - topR.y;
      x = topR.x + dx * Math.cos(ang) - dy * Math.sin(ang);
      y = topR.y + dx * Math.sin(ang) + dy * Math.cos(ang);
    }
    return { x, y };
  };

  // Higher resolution U breakpoints aligning cleanly with shoulder seams uLeft & uRight so torso and sleeves bend independently
  const uBreaks = [0, uLeft * 0.33, uLeft * 0.67, uLeft, uLeft + spanRatio * 0.25, 0.5, uRight - spanRatio * 0.25, uRight, uRight + (1 - uRight) * 0.33, uRight + (1 - uRight) * 0.67, 1.0];
  const rows = 12;
  ctx.save();
  ctx.globalAlpha = Math.max(0.3, Math.min(1, opts.opacity ?? 1));

  for (let r = 0; r < rows; r++) {
    const v0 = r / rows;
    const v1 = (r + 1) / rows;
    for (let c = 0; c < uBreaks.length - 1; c++) {
      const u0 = uBreaks[c];
      const u1 = uBreaks[c + 1];

      const p00 = mapUV(u0, v0), p10 = mapUV(u1, v0);
      const p01 = mapUV(u0, v1), p11 = mapUV(u1, v1);

      const s00 = { x: u0 * sw, y: v0 * sh }, s10 = { x: u1 * sw, y: v0 * sh };
      const s01 = { x: u0 * sw, y: v1 * sh }, s11 = { x: u1 * sw, y: v1 * sh };

      drawTexturedTriangle(ctx, shadedCanvas, s00, s10, s11, p00, p10, p11);
      drawTexturedTriangle(ctx, shadedCanvas, s00, s11, s01, p00, p11, p01);
    }
  }
  ctx.restore();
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

function drawPoseSkeleton(ctx, pose, canvasW) {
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
    this.frontImg = null;
    this.backImg = null;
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

  setGarmentImages(frontImg, backImg) {
    this.frontImg = frontImg;
    this.backImg = backImg || frontImg;
    this.render();
  }

  setGarmentImage(img) {
    this.setGarmentImages(img, img);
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

    const cols = 12;
    const rows = 14;
    const meshW = 145;
    const meshH = 170;
    const fov = 360;

    const project = (u, v, front) => {
      const x0 = (u - 0.5) * meshW;
      const y0 = (v - 0.5) * meshH;
      const normChest = (u - 0.5) / 0.48;
      const cyl = Math.sqrt(Math.max(0, 1 - normChest * normChest));
      const vProf = 0.65 + 0.35 * Math.sin(v * Math.PI);
      const z0 = (front ? -1 : 1) * cyl * 30 * vProf * (front ? 1 : 0.90);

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

          // Screen-space signed area check for proper 3D backface culling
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

    // Small orientation tag on 3D canvas
    const normRot = (((this.rotY * 180) / Math.PI) % 360 + 360) % 360;
    const isViewingBack = normRot > 90 && normRot < 270;
    ctx.fillStyle = "rgba(15, 23, 42, 0.78)";
    ctx.fillRect(8, 8, 92, 22);
    ctx.fillStyle = "#ffffff";
    ctx.font = "bold 11px Segoe UI, sans-serif";
    ctx.fillText(isViewingBack ? "3D BACK VIEW" : "3D FRONT VIEW", 14, 23);
  }
}
