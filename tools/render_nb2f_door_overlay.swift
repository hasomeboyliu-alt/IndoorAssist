import AppKit
import Foundation
import ImageIO
import UniformTypeIdentifiers

// Draws only generated, UNVERIFIED classroom-door data over the fixed base floor-plan PNG.
// The map-to-pixel conversion comes from the complete route-preview base map viewBox: -2 -5.5 97 22.
let arguments = CommandLine.arguments
guard arguments.count == 4 else {
    fputs("Usage: render_nb2f_door_overlay.swift base.png source-floorplan.json output.png\n", stderr)
    exit(2)
}

let baseURL = URL(fileURLWithPath: arguments[1])
let jsonURL = URL(fileURLWithPath: arguments[2])
let outputURL = URL(fileURLWithPath: arguments[3])

guard let source = CGImageSourceCreateWithURL(baseURL as CFURL, nil),
      let baseImage = CGImageSourceCreateImageAtIndex(source, 0, nil) else {
    fputs("Cannot read base PNG.\n", stderr)
    exit(1)
}
guard let data = try? Data(contentsOf: jsonURL),
      let document = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
      let rooms = document["rooms"] as? [[String: Any]] else {
    fputs("Cannot read rooms from source JSON.\n", stderr)
    exit(1)
}

let width = baseImage.width
let height = baseImage.height
guard let context = CGContext(data: nil, width: width, height: height,
                              bitsPerComponent: 8, bytesPerRow: 0,
                              space: CGColorSpaceCreateDeviceRGB(),
                              bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else {
    fputs("Cannot create output PNG context.\n", stderr)
    exit(1)
}
context.draw(baseImage, in: CGRect(x: 0, y: 0, width: width, height: height))
let orange = CGColor(red: 0.76, green: 0.42, blue: 0.0, alpha: 1.0)
context.setStrokeColor(orange)
context.setFillColor(orange)
context.setLineCap(.butt)
context.setLineWidth(CGFloat(width) * 0.22 / 97.0)

func mapPoint(_ point: [Any]) -> CGPoint? {
    guard point.count == 2, let x = point[0] as? Double, let y = point[1] as? Double else { return nil }
    let px = (x + 2.0) / 97.0 * Double(width)
    let pyFromTop = (y + 5.5) / 22.0 * Double(height)
    return CGPoint(x: px, y: Double(height) - pyFromTop)
}

for room in rooms {
    guard let doors = room["doors"] as? [[String: Any]] else { continue }
    for door in doors {
        guard let a = door["a"] as? [Any], let b = door["b"] as? [Any],
              let nav = door["nav_point"] as? [Any], let start = mapPoint(a),
              let end = mapPoint(b), let navPoint = mapPoint(nav) else { continue }
        context.beginPath()
        context.move(to: start)
        context.addLine(to: end)
        context.strokePath()
        let radius = CGFloat(width) * 0.12 / 97.0
        context.fillEllipse(in: CGRect(x: navPoint.x - radius, y: navPoint.y - radius,
                                       width: radius * 2, height: radius * 2))
    }
}

guard let result = context.makeImage(),
      let destination = CGImageDestinationCreateWithURL(outputURL as CFURL,
                                                         UTType.png.identifier as CFString, 1, nil) else {
    fputs("Cannot create output PNG.\n", stderr)
    exit(1)
}
CGImageDestinationAddImage(destination, result, nil)
guard CGImageDestinationFinalize(destination) else {
    fputs("Cannot write output PNG.\n", stderr)
    exit(1)
}
