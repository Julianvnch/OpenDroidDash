// Cuts the main subject out of a photo with the Vision framework of macOS 14. Usage: swift cut.swift photo.jpg out.png
import AppKit
import CoreImage
import Vision

let input = URL(fileURLWithPath: CommandLine.arguments[1])
let handler = VNImageRequestHandler(url: input)
let request = VNGenerateForegroundInstanceMaskRequest()
try handler.perform([request])
let result = request.results!.first!
// Take the subject in the middle, not the cars next to it.
let mask = result.instanceMask
CVPixelBufferLockBaseAddress(mask, .readOnly)
let w = CVPixelBufferGetWidth(mask), h = CVPixelBufferGetHeight(mask)
let row = CVPixelBufferGetBytesPerRow(mask)
let p = CVPixelBufferGetBaseAddress(mask)!.assumingMemoryBound(to: UInt8.self)
let id = Int(p[(h * 6 / 10) * row + w / 2])
CVPixelBufferUnlockBaseAddress(mask, .readOnly)
print("Subjects:", result.allInstances.count, "chosen:", id)
let buffer = try result.generateMaskedImage(ofInstances: IndexSet(integer: id), from: handler, croppedToInstancesExtent: false)
let image = CIImage(cvPixelBuffer: buffer)
try CIContext().writePNGRepresentation(of: image, to: URL(fileURLWithPath: CommandLine.arguments[2]), format: .RGBA8, colorSpace: CGColorSpace(name: CGColorSpace.sRGB)!)
// Print the outline so that details can be measured in the picture.
CVPixelBufferLockBaseAddress(buffer, .readOnly)
let bw = CVPixelBufferGetWidth(buffer), bh = CVPixelBufferGetHeight(buffer), br = CVPixelBufferGetBytesPerRow(buffer)
let b = CVPixelBufferGetBaseAddress(buffer)!.assumingMemoryBound(to: UInt8.self)
var x0 = bw, x1 = 0, y0 = bh, y1 = 0
for y in 0..<bh { for x in 0..<bw where b[y * br + x * 4 + 3] > 0 { x0 = min(x0, x); x1 = max(x1, x); y0 = min(y0, y); y1 = max(y1, y) } }
print("Size", bw, bh, "Outline", x0, y0, x1, y1)
