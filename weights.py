import json, subprocess, pathlib, hashlib
repo='Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF'
def get(url):
    return subprocess.check_output(['curl','-fsSL','--retry','3',url])
info=json.loads(get('https://huggingface.co/api/models/'+repo+'?blobs=true'))
file,=[f for f in info['siblings'] if f['rfilename'].lower().endswith('q4_k_m.gguf')]
path=pathlib.Path('assets/model.gguf')
path.parent.mkdir(exist_ok=True)
base='https://huggingface.co/'+repo+'/resolve/'+info['sha']+'/'
subprocess.run(['curl','-fLsS','--retry','3',base+file['rfilename'],'-o',str(path)],check=True)
with path.open('rb') as stream:
    digest=hashlib.file_digest(stream,'sha256').hexdigest()
if digest!=file['lfs']['sha256']: raise ValueError('GGUF checksum mismatch')
path.with_name('source.txt').write_text(base+file['rfilename']+'\n'+digest+'\nQwen2.5-Coder by Alibaba Cloud, Apache License 2.0')
path.with_name('LICENSE').write_bytes(pathlib.Path('/usr/share/common-licenses/Apache-2.0').read_bytes())
