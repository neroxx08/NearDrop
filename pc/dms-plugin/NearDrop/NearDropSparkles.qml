import QtQuick
import qs.Common

// Small drifting stars and sparkle bursts for NearDrop.
// Ported from the Android "top suction light" effect: tiny stars drift up into
// the top edge with a short trail and twinkle. The Canvas keeps it light and
// independent from the shell's QML modules.
Item {
    id: root

    property bool running: true
    property real density: 1.0
    property real speed: 1.0
    property color starColor: "#FFF2C7"
    property color accentColor: "#8BDBFF"
    property color coolColor: "#C9B8FF"
    property real maxAlpha: 1.0
    property real burstOriginX: 0.5
    property real burstOriginY: 0.4
    property real burstSize: 1.0
    property string burstKey: ""
    property bool trailEnabled: true
    property bool motionEnabled: true
    property bool glow: true

    readonly property bool motionOn: running && motionEnabled && !(typeof Theme !== "undefined" && Theme && Theme.reduceMotion)

    property real elapsed: 0
    property real burstStart: -100
    property var stars: []

    function frac(v) {
        return v - Math.floor(v);
    }

    function rand(i, salt) {
        return frac(Math.sin(i * 127.1 + salt * 311.7) * 43758.5453);
    }

    function css(c, a) {
        return "rgba(" + Math.round(Math.max(0, Math.min(1, c.r)) * 255) + ","
                + Math.round(Math.max(0, Math.min(1, c.g)) * 255) + ","
                + Math.round(Math.max(0, Math.min(1, c.b)) * 255) + ","
                + Math.max(0, Math.min(1, a)).toFixed(3) + ")";
    }

    function makeStar(i) {
        return {
            x: frac((i + 0.5) * 0.6180339887 + rand(i, 1) * 0.16),
            phase: rand(i, 2),
            rate: 0.7 + rand(i, 3) * 0.7,
            size: 1.1 + rand(i, 4) * 1.7,
            bright: 0.45 + rand(i, 5) * 0.55,
            pick: rand(i, 6),
            sway: 4 + rand(i, 7) * 10,
            trail: rand(i, 8) > 0.42,
            sparkle: rand(i, 9) > 0.62
        };
    }

    function rebuild() {
        var count = Math.round((Math.max(1, width) * Math.max(1, height)) / 5600 * Math.max(0.1, density));
        count = Math.max(3, Math.min(36, count));
        var list = [];
        for (var i = 0; i < count; i++)
            list.push(makeStar(i));
        stars = list;
        canvas.requestPaint();
    }

    function burst() {
        burstStart = elapsed;
        canvas.requestPaint();
    }

    function drawSparkle(ctx, x, y, r, rot, color) {
        ctx.save();
        ctx.translate(x, y);
        ctx.rotate(rot);
        ctx.fillStyle = color;
        ctx.beginPath();
        ctx.moveTo(0, -r);
        ctx.quadraticCurveTo(r * 0.18, -r * 0.18, r, 0);
        ctx.quadraticCurveTo(r * 0.18, r * 0.18, 0, r);
        ctx.quadraticCurveTo(-r * 0.18, r * 0.18, -r, 0);
        ctx.quadraticCurveTo(-r * 0.18, -r * 0.18, 0, -r);
        ctx.closePath();
        ctx.fill();
        ctx.restore();
    }

    onWidthChanged: rebuild()
    onHeightChanged: rebuild()
    onDensityChanged: rebuild()
    onRunningChanged: canvas.requestPaint()
    onBurstKeyChanged: {
        if (burstKey.length > 0 && motionOn)
            burst();
    }
    onStarColorChanged: canvas.requestPaint()
    onAccentColorChanged: canvas.requestPaint()

    Component.onCompleted: {
        elapsed = Date.now() / 1000;
        rebuild();
    }

    Timer {
        interval: 33
        repeat: true
        running: root.motionOn && root.visible
        onTriggered: {
            root.elapsed = Date.now() / 1000;
            canvas.requestPaint();
        }
    }

    Canvas {
        id: canvas
        anchors.fill: parent
        antialiasing: true
        onPaint: {
            var ctx = getContext("2d");
            ctx.clearRect(0, 0, width, height);
            if (width < 2 || height < 2 || !root.running)
                return;
            // Reduced motion: no drifting stars and no burst.
            if (!root.motionOn)
                return;

            var w = width;
            var h = height;
            var t = root.elapsed;
            var staticMode = !root.motionOn;
            var list = root.stars;
            var i;

            // Ambient stars rising into the top edge.
            for (i = 0; i < list.length; i++) {
                var s = list[i];
                var p = staticMode ? s.phase : root.frac(t * (0.14 + s.rate * 0.1) * root.speed + s.phase);
                var absorb = Math.pow(p, 1.8);
                var y = 3 + (h - 6) * (1 - absorb);
                var fadeIn = Math.min(1, p / 0.14);
                var fadeOut = 1 - Math.max(0, Math.min(1, (p - 0.78) / 0.22));
                var twinkleRate = Math.round(4 + 3 * s.bright);
                var twinkle = staticMode ? 1.0 : 0.75 + 0.25 * Math.sin(t * root.speed * twinkleRate + s.phase * 12);
                var alpha = Math.max(0, Math.min(1, fadeIn * fadeOut * twinkle * s.bright * root.maxAlpha));
                if (staticMode)
                    alpha = Math.max(0, Math.min(1, 0.5 * s.bright * root.maxAlpha));
                if (alpha <= 0.015)
                    continue;
                var sway = staticMode ? 0 : Math.sin(p * 5.5 + s.phase * 9) * s.sway * (1 - absorb) * 0.45;
                var x = s.x * w + sway;
                var radius = s.size * (1 - 0.3 * absorb);
                var col = s.pick < 0.55 ? root.starColor : (s.pick < 0.8 ? root.accentColor : root.coolColor);

                // Soft dark halo keeps the stars readable on light wallpapers.
                ctx.fillStyle = "rgba(0,0,0," + (alpha * (root.glow ? 0.10 : 0.04)).toFixed(3) + ")";
                ctx.beginPath();
                ctx.arc(x, y, radius * 3.4, 0, Math.PI * 2);
                ctx.fill();

                if (s.trail && root.trailEnabled && !staticMode) {
                    var trailLen = 5 + 20 * absorb;
                    ctx.strokeStyle = root.css(col, alpha * 0.32);
                    ctx.lineWidth = Math.max(0.8, radius * 0.9);
                    ctx.lineCap = "round";
                    ctx.beginPath();
                    ctx.moveTo(x, y + radius);
                    ctx.lineTo(x, y + radius + trailLen);
                    ctx.stroke();
                }

                if (root.glow) {
                    ctx.fillStyle = root.css(col, alpha * 0.2);
                    ctx.beginPath();
                    ctx.arc(x, y, radius * 3.2, 0, Math.PI * 2);
                    ctx.fill();
                }

                ctx.fillStyle = root.css(col, alpha);
                ctx.beginPath();
                ctx.arc(x, y, radius, 0, Math.PI * 2);
                ctx.fill();

                if (s.sparkle) {
                    var arm = radius * 3.0;
                    ctx.strokeStyle = root.css(col, alpha * 0.72);
                    ctx.lineWidth = Math.max(0.7, radius * 0.55);
                    ctx.lineCap = "round";
                    ctx.beginPath();
                    ctx.moveTo(x - arm, y);
                    ctx.lineTo(x + arm, y);
                    ctx.moveTo(x, y - arm);
                    ctx.lineTo(x, y + arm);
                    ctx.stroke();
                }
            }

            // Sparkle burst on request arrival / tab change / action.
            if (root.burstStart > 0 && root.motionOn && root.glow) {
                var bp = (t - root.burstStart) / 1.05;
                if (bp >= 0 && bp <= 1) {
                    var cx = w * root.burstOriginX;
                    var cy = h * root.burstOriginY;
                    var spread = Math.min(w, h) * 0.34 + 26 * root.burstSize;
                    for (var j = 0; j < 12; j++) {
                        var ang = (j / 12) * Math.PI * 2 + root.rand(j, 11) * 0.5;
                        var dist = spread * (0.55 + 0.45 * root.rand(j, 12)) * Math.pow(bp, 0.55);
                        var bx = cx + Math.cos(ang) * dist * 1.25;
                        var by = cy + Math.sin(ang) * dist * 0.72;
                        var bs = (3.2 + 3.4 * root.rand(j, 13)) * root.burstSize * (1 - 0.55 * bp);
                        var ba = (1 - bp) * (0.55 + 0.45 * root.rand(j, 14));
                        var color = j % 3 === 0 ? root.accentColor : root.starColor;
                        root.drawSparkle(ctx, bx, by, bs, root.frac(bp * 0.6 + root.rand(j, 15)), root.css(color, ba));
                    }
                }
            }
        }
    }
}
