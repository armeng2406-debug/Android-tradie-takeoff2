const fs = require('node:fs');
const path = require('node:path');
const app = '/workspace/ordered/artifacts/tradie-takeoff';
const { PDFDocument, StandardFonts, rgb } = require(path.join(app, 'node_modules/pdf-lib'));
const dist = path.join(__dirname, 'dist');
async function build() {
  fs.rmSync(dist, { recursive: true, force: true });
  fs.cpSync(path.join(__dirname, 'app-build'), dist, { recursive: true });
  const pdf = await PDFDocument.create();
  pdf.setTitle('Tradie Takeoff practice drawing');
  const font = await pdf.embedFont(StandardFonts.Helvetica);
  const page = pdf.addPage([700, 920]);
  const ink = rgb(.12,.16,.23);
  const label = (text,x,y,size=14) => page.drawText(text,{x,y,size,font,color:ink});
  const line = (x,y,toX,toY,thickness=1) => page.drawLine({start:{x,y},end:{x:toX,y:toY},thickness,color:ink});
  const rect = (x,y,width,height,borderWidth=2) => page.drawRectangle({x,y,width,height,borderColor:ink,borderWidth});
  label('Tradie Takeoff practice drawing',60,860,25);
  label('P01  |  Ground floor plumbing layout  |  Dimensions in mm',60,830);
  line(100,770,600,770); line(100,754,100,782); line(600,754,600,782);
  line(95,765,105,775); line(595,765,605,775); label('5000 mm',320,778);
  rect(100,300,500,410,4); line(100,510,600,510,3); line(355,510,355,710,3);
  label('BATHROOM',123,682); label('LAUNDRY',378,682); label('KITCHEN',123,475);
  for (const [code,x,y] of [['WC-1',142,610],['WB-1',250,635],['SH-1',245,555],['FW-1',155,530],['LT-1',410,594],['WM-1',515,560],['KS-1',420,420]]) {
    rect(x-8,y-8,70,31); label(code,x,y);
  }
  page.drawCircle({x:360,y:240,size:6,borderColor:ink,borderWidth:2}); label('Practice sewer outlet',377,235);
  label('Sample drawing for testing only',60,95); label('P01',592,95,22);
  const folder = dist;
  fs.mkdirSync(folder,{recursive:true});
  fs.writeFileSync(path.join(folder,'practice-plan.pdf'),await pdf.save());
  fs.copyFileSync(path.join(__dirname,'practice.js'),path.join(dist,'practice.js'));
  fs.copyFileSync(path.join(app,'node_modules/pdf-lib/dist/pdf-lib.min.js'),path.join(dist,'pdf-lib.min.js'));
  for (const name of ['drainage-sample-plan.webp','residential-untraced.webp','water-untraced.webp']) {
    fs.rmSync(path.join(dist,'brand',name),{force:true});
  }
  fs.copyFileSync(path.join(__dirname,'practice.css'),path.join(dist,'practice.css'));
  const index = fs.readFileSync(path.join(dist,'index.html'),'utf8')
    .replace('<head>','<head><link rel="stylesheet" href="/practice.css"><script defer src="/pdf-lib.min.js"></script><script src="/practice.js"></script>')
    .replace(/<title>.*?<\/title>/,'<title>Tradie Takeoff Phone Test</title>');
  fs.writeFileSync(path.join(dist,'index.html'),index);
  const deep = path.join(dist,'projects/practice/files/practice-plan');
  fs.mkdirSync(deep,{recursive:true});
  fs.writeFileSync(path.join(deep,'index.html'),index);
  fs.writeFileSync(path.join(dist,'404.html'),index);
}
build().catch(error=>{console.error(error);process.exitCode=1});
