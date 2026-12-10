import {registerHooks} from 'node:module';
registerHooks({resolve(s,c,next){try{return next(s,c)}catch(e){if(e.code==='ERR_MODULE_NOT_FOUND' && c.parentURL?.includes('/@material/material-color-utilities/') && /^\.\.?\//.test(s) && !s.endsWith('.js'))return next(s+'.js',c);throw e;}}});
