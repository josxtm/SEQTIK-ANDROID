/* SPDX-License-Identifier: GPL-3.0-only; original CS-1 DSP by twochannels, DOCK adaptation Joakim Eriksson. */
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <pthread.h>
#define FS 44100u
#define HALF_FRAMES 256u
#include "cs1_dsp.h"
#define NV 8u                     
#define NCH 2u                    
#define NTICK (HALF_FRAMES / CTL) 
#define CHO_LEN 2048u                    
#define DLY_LEN 49152u                   
#define RV_AP0_L 995u
#define RV_AP0_R 1345u
#define RV_D1_L 6590u
#define RV_D1_R 5505u
#define RV_AP1_L 2664u
#define RV_AP1_R 3931u
#define RV_D2_L 4681u
#define RV_D2_R 6241u
#define SH_LEN 8192u                     












#if HALF_FRAMES != NTICK * CTL
#error "HALF_FRAMES must be a multiple of CTL"
#endif

enum { FT_16 = 0, FT_8, FT_53, FT_4, FT_27, FT_2 };  
enum { W_SAW = 0, W_PULSE, W_BOTH };                 
enum { LW_SINE = 0, LW_TRI, LW_SAW, LW_SAWDN, LW_SQR, LW_NOISE };   

typedef struct {                  

    uint8_t feet, wave, pw, pwm;                      
    uint8_t pwm_spd, noise, sine, vcf_lv, level;      

    uint8_t hp_cut, hp_res, lp_cut, lp_res;           
    uint8_t f_il, f_al, f_a, f_d, f_r;                
    uint8_t v_a, v_d, v_s, v_r;                       
    uint8_t it_brill, it_level, at_brill, at_level;   
} chan_patch_t;
typedef struct {
    chan_patch_t ch[NCH];
    uint8_t lfo_spd, lfo_wave, lfo_vco, lfo_vcf, lfo_vca;   
    uint8_t brill, reso, volume;                      
    uint8_t detune, porta, gliss, pbend;              

    uint8_t at_spd, at_vco, at_vcf;                   
    uint8_t rm_mod, rm_spd, rm_depth, rm_a, rm_d;     
    uint8_t cho_mode, cho_spd, cho_depth;             
    uint8_t aat_delay, aat_rise, aat_level, aat_fall; 


    uint8_t dly_time, dly_fb, dly_mix, dly_ping, dly_damp;   
    uint8_t rv_mix, rv_size, rv_damp, rv_shim;        
    uint8_t rv_shift;                                 
    uint8_t mix;                                      
    uint8_t vintage;                                  
    uint8_t dly_sync, lfo_sync;                       
    uint8_t kb_bl, kb_bh, kb_ll, kb_lh;               
    uint8_t dly_tape;                                 
    uint8_t ph_rate, ph_depth, ph_fb, ph_mix;         
    uint8_t unison;                                   
    uint8_t drive, eq_lo, eq_hi, drive_lv;            
} patch_t;
_Static_assert(sizeof(patch_t) <= 124, "the patch fits a 128-byte bank slot with its header");
enum { CHO_OFF = 0, CHO_CHORUS, CHO_TREMOLO, CHO_FLANGE };

typedef struct {
    uint32_t ph;                  
    int32_t h1, h2, l1, l2;       
    int32_t fenv, fenv_inc;       
    int32_t venv;                 
    int32_t amp;                  
    int32_t at16;                 
    uint8_t fstage, vstage;       
    svf_t hp, lp;
    int32_t hp_key, lp_key;       
} chan_state_t;
typedef struct {
    volatile uint8_t note, vel, gate;   
    volatile uint8_t at;                
    volatile uint16_t at_eff;           
    uint32_t aat_t;                     
    int32_t aat;                        
    volatile uint32_t trig;             
    volatile uint8_t active;            
    uint32_t seen;                      
    uint32_t age;                       
    int32_t pitch256;                   
    int32_t pb256;                      
    int32_t drift, drift_to;            
    uint32_t drift_rng;                 
    volatile int32_t from256;           
    volatile int32_t uni256;            
    chan_state_t c[NCH];
} voice_t;


typedef struct CS1Ctx {pthread_t owner;int configured;
patch_t m_patch;
voice_t m_voices[NV];
int32_t m_bend256;
int32_t m_tune256;
int32_t m_rib_target256;
int32_t m_rib256;
uint32_t m_rm_trig;
uint8_t m_aat_on;
uint8_t m_tone_set;
svf_t m_tone_c;
int32_t m_dc_x;
int32_t m_dc_y;
int32_t m_tone_s1;
int32_t m_tone_s2;
uint32_t m_sync_dly;
uint32_t m_sync_lfo;
uint32_t m_lfo_reset;
uint32_t m_lfo_reset_seen;
int32_t m_last256;
int32_t m_g_lfo[NTICK];
int32_t m_g_pwm[NCH][NTICK];
int16_t m_g_noise[HALF_FRAMES];
int32_t m_g_mix[2][HALF_FRAMES];
int32_t m_g_at;
uint32_t m_lfo_ph;
uint32_t m_pwm_ph[NCH];
uint32_t m_noise_st;
int32_t m_lfo_sh;
uint32_t m_rm_ph;
uint32_t m_rm_seen;
int32_t m_rm_env;
uint8_t m_rm_stage;
int16_t m_cho_line[CHO_LEN];
uint32_t m_cho_w;
uint32_t m_cho_ph;
int32_t m_cho_fb;
int32_t m_eq_lo[2];
int32_t m_eq_hi[2];
int16_t m_dly_line[DLY_LEN];
uint32_t m_dly_w;
int32_t m_dly_lp;
uint32_t m_dly_wow;
uint32_t m_dly_flt;
uint32_t m_dly_hot;
int32_t m_dly_m16;
int32_t m_dly_m16_d;
int32_t m_ph_x[2][6];
int32_t m_ph_y[2][6];
int32_t m_ph_last[2];
int32_t m_ph_a[2];
int32_t m_ph_a_d[2];
uint32_t m_ph_lfo;
int16_t m_rv_pre[1024];
int32_t m_rv_in1[210];
int32_t m_rv_in2[158];
int32_t m_rv_in3[561];
int32_t m_rv_in4[410];
int32_t m_rv_ap0l[RV_AP0_L + 64u];
int32_t m_rv_ap0r[RV_AP0_R + 64u];
int32_t m_rv_d1l[RV_D1_L];
int32_t m_rv_d1r[RV_D1_R];
int32_t m_rv_ap1l[RV_AP1_L];
int32_t m_rv_ap1r[RV_AP1_R];
int32_t m_rv_d2l[RV_D2_L];
int32_t m_rv_d2r[RV_D2_R];
int16_t m_sh_line[SH_LEN];
uint32_t m_rv_w;
uint32_t m_sh_w;
uint32_t m_sh_ph;
uint32_t m_rv_lfo[2];
int32_t m_rv_m16[2];
uint32_t m_rv_wi[4];
uint32_t m_rv_wap0[2];
uint32_t m_rv_wd1[2];
uint32_t m_rv_wap1[2];
uint32_t m_rv_wd2[2];
int32_t m_rv_bw;
int32_t m_rv_lpl;
int32_t m_rv_lpr;
int32_t m_rv_fbl;
int32_t m_rv_fbr;
int32_t m_rv_dcxl;
int32_t m_rv_dcyl;
int32_t m_rv_dcxr;
int32_t m_rv_dcyr;
int32_t m_sh_fb;
int32_t m_sh_lp;
uint32_t m_rv_hot;
int32_t m_g_st[2u * HALF_FRAMES];
int32_t m_rv_src[2u * HALF_FRAMES];
int32_t m_rv_wet[2u * HALF_FRAMES];
uint32_t m_audio_cycles;
int32_t m_out_peak;
uint32_t m_voice_ages;
} CS1Ctx;


        
        
  
                  
       
     
 


                

      
      
     

      


            
       
    
   
                    

                  

static int32_t lfo_shape(CS1Ctx *ctx, uint32_t ph, uint32_t wave)
{
    int32_t s;
    switch (wave) {
    default: return sine_i(ph);
    case LW_TRI: s = (int32_t)(ph >> 15); return s < 65536 ? s - 32768 : 98303 - s;
    case LW_SAW: return (int32_t)(ph >> 16) - 32768;
    case LW_SAWDN: return 32767 - (int32_t)(ph >> 16);
    case LW_SQR: return ph < 0x80000000u ? 32767 : -32767;
    }
}

static void block_prepare(CS1Ctx *ctx)
{
    uint32_t t, i, ch, spd;
    ctx->m_rib256 += (ctx->m_rib_target256 - ctx->m_rib256) >> 2;        
    ctx->m_g_at = 0;
    for (i = 0; i < NV; i++)
        if (ctx->m_voices[i].active && (ctx->m_voices[i].at_eff >> 8) > ctx->m_g_at) ctx->m_g_at = ctx->m_voices[i].at_eff >> 8;
    spd = ctx->m_patch.lfo_spd + ((127u - ctx->m_patch.lfo_spd) * (uint32_t)ctx->m_g_at * ctx->m_patch.at_spd >> 14);   
    if (ctx->m_lfo_reset != ctx->m_lfo_reset_seen) { ctx->m_lfo_reset_seen = ctx->m_lfo_reset; ctx->m_lfo_ph = 0; }
    for (t = 0; t < NTICK; t++) {
        uint32_t was = ctx->m_lfo_ph;
        ctx->m_lfo_ph += ctx->m_patch.lfo_sync ? ctx->m_sync_lfo : LFO_INC[spd > 127u ? 127u : spd];
        if (ctx->m_lfo_ph < was) ctx->m_lfo_sh = (int32_t)(noise32(&ctx->m_noise_st) & 0xFFFEu) - 32767;   
        ctx->m_g_lfo[t] = ctx->m_patch.lfo_wave == LW_NOISE ? ctx->m_lfo_sh : lfo_shape(ctx, ctx->m_lfo_ph, ctx->m_patch.lfo_wave);
        for (ch = 0; ch < NCH; ch++) {
            ctx->m_pwm_ph[ch] += LFO_INC[ctx->m_patch.ch[ch].pwm_spd];
            ctx->m_g_pwm[ch][t] = lfo_shape(ctx, ctx->m_pwm_ph[ch], LW_TRI);
        }
    }
    for (i = 0; i < HALF_FRAMES; i++)
        ctx->m_g_noise[i] = (int16_t)((int32_t)(noise32(&ctx->m_noise_st) >> 17) - 16384);
}


static inline void venv_tick(CS1Ctx *ctx, chan_state_t *s, const chan_patch_t *p, uint32_t gate)
{
    int32_t target, diff;
    if (!gate && s->vstage && s->vstage < 4)
        s->vstage = 4;
    switch (s->vstage) {
    case 1:                                            
        s->venv += ((1 << 15) * (int32_t)ATT_Q16[p->v_a]) >> 7;
        if (s->venv >= (1 << 24)) { s->venv = 1 << 24; s->vstage = 2; }
        break;
    case 2:                                            
        target = (int32_t)p->v_s << 17;
        diff = target - s->venv;
        s->venv += ((diff >> 9) * (int32_t)DEC_Q16[p->v_d]) >> 7;
        if (s->venv - target < 2048 && s->venv - target > -2048) { s->venv = target; s->vstage = 3; }
        break;
    case 4:                                            
        s->venv -= ((s->venv >> 9) * (int32_t)DEC_Q16[p->v_r]) >> 7;
        if (s->venv < 4096) { s->venv = 0; s->vstage = 0; }
        break;
    default:
        break;
    }
}
static inline void fenv_tick(CS1Ctx *ctx, chan_state_t *s, const chan_patch_t *p, uint32_t gate)
{
    int32_t al = ((int32_t)p->f_al - 64) << 12;        
    int32_t il = ((int32_t)p->f_il - 64) << 12;
    if (!gate && s->fstage < 3)
        s->fstage = 3;
    switch (s->fstage) {
    case 0:                                            
        s->fenv += s->fenv_inc;
        if ((s->fenv_inc >= 0 && s->fenv >= al) || (s->fenv_inc < 0 && s->fenv <= al)) { s->fenv = al; s->fstage = 1; }
        break;
    case 1:                                            
        s->fenv -= ((s->fenv >> 6) * (int32_t)DEC_Q16[p->f_d]) >> 10;
        if (s->fenv < 64 && s->fenv > -64) { s->fenv = 0; s->fstage = 2; }
        break;
    case 3:                                            
        s->fenv += (((il - s->fenv) >> 6) * (int32_t)DEC_Q16[p->f_r]) >> 10;
        break;
    default:
        break;
    }
}
static void chan_trigger(CS1Ctx *ctx, chan_state_t *s, const chan_patch_t *p)
{
    int32_t il = ((int32_t)p->f_il - 64) << 12, al = ((int32_t)p->f_al - 64) << 12;
    s->fenv = il;
    s->fenv_inc = (((al - il) >> 4) * (int32_t)ATT_Q16[p->f_a]) >> 12;
    if (!s->fenv_inc) s->fenv_inc = al >= il ? 1 : -1;
    s->fstage = 0;
    s->vstage = 1;                                     
}


static const int8_t FEET_SEMIS[6] = {-12, 0, 7, 12, 19, 24};
static void chan_render(CS1Ctx *ctx, voice_t *v, uint32_t ch, int32_t *mix)
{
    chan_state_t *s = &v->c[ch];
    const chan_patch_t *p = &ctx->m_patch.ch[ch];
    uint32_t t, i, wave = p->wave, ph = s->ph;
    int32_t h1 = s->h1, h2 = s->h2, l1 = s->l1, l2 = s->l2;
    int32_t bal = ch ? (ctx->m_patch.mix < 64u ? ctx->m_patch.mix * 2 : 127) : (ctx->m_patch.mix > 64u ? (127 - ctx->m_patch.mix) * 2 : 127);
    int32_t lo_w = v->note < 60u ? 60 - (int32_t)v->note : 0, hi_w = v->note > 60u ? (int32_t)v->note - 60 : 0;   
    int32_t kbe = ((int32_t)ctx->m_patch.kb_bl - 64) * lo_w + ((int32_t)ctx->m_patch.kb_bh - 64) * hi_w;              
    int32_t kbc16 = kbe < 0 ? -((-kbe * 10923) >> 16) : (kbe * 10923) >> 16;                           
    int32_t kbc_lv = clamp(32767 + (((int32_t)ctx->m_patch.kb_ll - 64) * lo_w + ((int32_t)ctx->m_patch.kb_lh - 64) * hi_w) * 14, 0, 32767);
    int32_t level = mulq15(mulq15(p->level * 258, bal * 258), kbc_lv), sine_lv = p->sine * 258, noise_lv = p->noise * 258, vcf_lv = p->vcf_lv * 258;
    int32_t vel = v->vel, at_to = v->at_eff, at_from = s->at16;    
    int32_t vel_q15 = 32767 - mulq15(p->it_level * 258, (127 - vel) * 258);     
    int32_t itouch16 = ((vel - 64) * p->it_brill * 6) >> 7;                     
    int32_t kbd16 = ((int32_t)v->note - 60) * 16;      
    int32_t brill16 = ((int32_t)ctx->m_patch.brill - 64) * 12, reso = (int32_t)ctx->m_patch.reso - 64;
    int32_t pitch256 = v->pitch256 + v->pb256 + FEET_SEMIS[p->feet] * 256 + (ch ? ((int32_t)ctx->m_patch.detune - 64) * 2 : 0);
    int32_t vca_depth = ctx->m_patch.lfo_vca * 258;
    s->at16 = at_to;
    if (!level && !s->amp) {                            
        for (t = 0; t < NTICK; t++) { venv_tick(ctx, s, p, v->gate); fenv_tick(ctx, s, p, v->gate); }
        goto done;
    }
    for (t = 0; t < NTICK; t++) {
        int32_t lfo = ctx->m_g_lfo[t], amp0 = s->amp, amp1, cut16, hp_k, lp_k, pw_d;
        int32_t at = at_from + (((at_to - at_from) * (int32_t)(t + 1u)) >> 3);   
        int32_t at_q15 = 32767 - mulq15(p->at_level * 129, 32767 - at);          
        int32_t touch16 = itouch16 + ((mulq15(at, p->at_brill * 258) * 576) >> 15);   
        int32_t vco_k = clamp((int32_t)ctx->m_patch.lfo_vco + (mulq15(at, ctx->m_patch.at_vco * 258) >> 8), 0, 127);   
        int32_t vcf_k = clamp((int32_t)ctx->m_patch.lfo_vcf + (mulq15(at, ctx->m_patch.at_vcf * 258) >> 8), 0, 127);   
        int32_t vco_depth = (vco_k * vco_k * 16645) >> 23;   
        int32_t vcf_depth = (vcf_k * vcf_k * 24967) >> 20;   
        uint32_t inc, pw;
        venv_tick(ctx, s, p, v->gate);
        fenv_tick(ctx, s, p, v->gate);
        if (!s->vstage && !amp0) {                     
            s->amp = 0;
            goto done;
        }
        
        amp1 = mulq15(mulq15(mulq15(s->venv >> 9, vel_q15), at_q15), level);
        if (vca_depth)
            amp1 = mulq15(amp1, 32767 - mulq15(vca_depth, (32767 - lfo) >> 1));
        if (!s->vstage) amp1 = 0;
        s->amp = amp1;
        
        inc = pitch_inc256(pitch256 + ((lfo * vco_depth) >> 11));
        
        pw_d = p->pw * 7598415 + mulq15(ctx->m_g_pwm[ch][t], p->pwm) * 7598415;
        pw = 0x80000000u + (uint32_t)clamp(pw_d, -966367641, 966367641);
        
        cut16 = (s->fenv >> 8) + brill16 + ((lfo * vcf_depth) >> 15) + kbd16 + kbc16 + touch16;   
        hp_k = SVF_K(clamp(p->hp_res + reso, 0, 127));
        lp_k = SVF_K(clamp(p->lp_res + reso, 0, 127));
        {                                              
            int32_t hc = 128 + p->hp_cut * 15 + cut16, lc = 256 + p->lp_cut * 15 + cut16;   
            int32_t hk = hc * 16384 + hp_k, lk = lc * 16384 + lp_k;
            if (hk != s->hp_key) { s->hp_key = hk; svf_coef(&s->hp, hc, hp_k); }
            if (lk != s->lp_key) { s->lp_key = lk; svf_coef(&s->lp, lc, lp_k); }
        }
        for (i = 0; i < CTL; i++) {
            int32_t x, lp, hp, amp = amp0 + (((amp1 - amp0) * (int32_t)i) >> 5);
            x = osc_saw(ph, inc);
            if (wave != W_SAW) {                       
                int32_t pl = (x - osc_saw(ph + pw, inc)) >> 1;
                x = wave == W_PULSE ? pl : (x + pl) >> 1;
            }
            if (noise_lv)
                x += mulq15(ctx->m_g_noise[t * CTL + i], noise_lv);
            svf_step(&s->hp, x, &h1, &h2, &lp, &hp);
            svf_step(&s->lp, clamp(hp, -65535, 65535), &l1, &l2, &lp, &x);
#ifndef CH_KNEE
#define CH_KNEE 24000
#endif
            x = mulq15(soft_knee(lp, CH_KNEE), vcf_lv);
            if (sine_lv)
                x -= mulq15(sine_i(ph), sine_lv);   
            ph += inc;
            mix[t * CTL + i] += mulq15(clamp(x, -65535, 65535), amp);   
        }
    }
done:
    s->ph = ph;
    s->h1 = h1; s->h2 = h2; s->l1 = l1; s->l2 = l2;
}



static void auto_at_block(CS1Ctx *ctx, voice_t *w)
{
    uint32_t lvl = ctx->m_patch.aat_level, wait = (uint32_t)ctx->m_patch.aat_delay * ctx->m_patch.aat_delay * 5512u >> 14;   
    int32_t target = (int32_t)lvl << 17, cur = w->aat, at;
    if (ctx->m_aat_on && lvl && w->gate) {
        if (w->aat_t < 0xFFFFu) w->aat_t++;
        if (w->aat_t * NTICK > wait) {                 
            uint32_t rise = 2u + ((uint32_t)ctx->m_patch.aat_rise * ctx->m_patch.aat_rise * 881u >> 14);   
            int32_t step = target / (int32_t)rise;
            cur = cur + step > target ? target : cur + step;
        }
    } else {
        uint32_t fall = 1u + ((uint32_t)ctx->m_patch.aat_fall * ctx->m_patch.aat_fall * 881u >> 14);
        cur -= cur / (int32_t)fall + 1;
        if (cur < 0) cur = 0;
    }
    w->aat = cur;
    at = cur >> 9;                                     
    w->at_eff = (uint16_t)(at > (int32_t)w->at * 258 ? at : (int32_t)w->at * 258);
}



static void voices_render(CS1Ctx *ctx, uint32_t first, uint32_t step, int32_t *mix)
{
    uint32_t v, ch, i;
    for (i = 0; i < HALF_FRAMES; i++)
        mix[i] = 0;
    for (v = first; v < NV; v += step) {
        voice_t *w = &ctx->m_voices[v];
        uint32_t trig = w->trig, any = 0;
        int32_t target = (int32_t)w->note * 256 + ctx->m_tune256 + w->uni256 + ctx->m_bend256 + ctx->m_rib256 + (((w->drift >> 8) * (int32_t)ctx->m_patch.vintage) >> 7);
        if (trig != w->seen) {                         
            w->seen = trig;
            w->pitch256 = ctx->m_patch.porta ? w->from256 + ctx->m_tune256 + w->uni256 + ctx->m_bend256 + ctx->m_rib256 : target;
            w->pb256 = -(((int32_t)w->vel * ctx->m_patch.pbend) >> 5);   
            w->aat_t = 0;                              
            for (ch = 0; ch < NCH; ch++)
                chan_trigger(ctx, &w->c[ch], &ctx->m_patch.ch[ch]);
        }
        if (ctx->m_patch.porta) {                             
            int32_t step = (12 * 256 * (int32_t)HALF_FRAMES) / (int32_t)(2u * FS * ctx->m_patch.porta * ctx->m_patch.porta / 16129u + 1u);
            int32_t d = target - w->pitch256;
            if (d > step) w->pitch256 += step;
            else if (d < -step) w->pitch256 -= step;
            else w->pitch256 = target;
            if (ctx->m_patch.gliss && w->pitch256 != target)  
                w->pitch256 = ((w->pitch256 + 128) & ~255) ;
        } else
            w->pitch256 = target;
        w->pb256 -= w->pb256 >> 4;                     
        auto_at_block(ctx, w);
        if (ctx->m_patch.vintage) {                           

            uint32_t r = noise32(&w->drift_rng);
            if ((r & 255u) < 2u)                       
                w->drift_to = ((int32_t)((r >> 8) & 63u) - 32) << 8;
            w->drift += (w->drift_to - w->drift) >> 6;   
        } else
            w->drift = w->drift_to = 0;
        for (ch = 0; ch < NCH; ch++) {
            chan_render(ctx, w, ch, mix);
            any |= w->c[ch].vstage;
        }
        w->active = any != 0;
    }
}



                   
                 
static void ring_mod(CS1Ctx *ctx, int32_t *mix, uint32_t n)
{
    int32_t mod = ctx->m_patch.rm_mod * 258, dry = 32767 - mod;
    uint32_t t, i;
    if (ctx->m_rm_seen != ctx->m_rm_trig) { ctx->m_rm_seen = ctx->m_rm_trig; ctx->m_rm_stage = 1; }
    for (t = 0; t < n / CTL; t++) {
        uint32_t idx;
        uint32_t inc;
        if (ctx->m_rm_stage == 1) {
            ctx->m_rm_env += ((1 << 15) * (int32_t)ATT_Q16[ctx->m_patch.rm_a]) >> 16;
            if (ctx->m_rm_env >= 32767) { ctx->m_rm_env = 32767; ctx->m_rm_stage = 2; }
        } else if (ctx->m_rm_stage == 2) {
            ctx->m_rm_env -= (ctx->m_rm_env * (int32_t)DEC_Q16[ctx->m_patch.rm_d]) >> 16;
            if (ctx->m_rm_env < 64) { ctx->m_rm_env = 0; ctx->m_rm_stage = 0; }
        }
        idx = ctx->m_patch.rm_spd + ((uint32_t)ctx->m_rm_env * ctx->m_patch.rm_depth >> 15);
        inc = RM_INC[idx > 127u ? 127u : idx];
        if (!mod) { ctx->m_rm_ph += inc * CTL; continue; }
        for (i = t * CTL; i < (t + 1u) * CTL; i++) {
            int32_t x = mix[i];
            mix[i] = mulq15(x, dry) + mulq15(mulq15(x, sine_i(ctx->m_rm_ph)), mod);
            ctx->m_rm_ph += inc;
        }
    }
}







                   
static void chorus(CS1Ctx *ctx, const int32_t *mix, int32_t *out, uint32_t n)
{
    uint32_t mode = ctx->m_patch.cho_mode, i;
    uint32_t spd = ctx->m_patch.cho_spd * 100u / 127u;          
    int32_t depth = ctx->m_patch.cho_depth * 258, base, swing, trem;
    if (!mode) {
        for (i = 0; i < n; i++) { out[2u * i] += mix[i]; out[2u * i + 1u] += mix[i]; }
        return;
    }
    base = (14 * 441 / 10) << 8;                         
    swing = mode == CHO_CHORUS ? (depth * 2816) >> 10 : ((depth >> 2) * 2816) >> 10;   
    trem = mode == CHO_TREMOLO ? depth >> 1 : depth >> 4;
    if (mode == CHO_FLANGE) {                            
        base = 66 << 8; swing = (depth * 13568) >> 15; trem = 0; spd = (spd * 3u) >> 2;
    }
    for (i = 0; i < n; i++) {
        int32_t l, r, lf, d, dl, dr;
        uint32_t ip, fr;
        ctx->m_cho_line[ctx->m_cho_w % CHO_LEN] = (int16_t)clamp(mix[i] + (mode == CHO_FLANGE ? mulq15(ctx->m_cho_fb, 20000) : 0), -32767, 32767);
        if ((i & 7u) == 0u) ctx->m_cho_ph += LFO_INC[spd] * 8u / CTL;  
        lf = sine_i(ctx->m_cho_ph);
        d = base + (((swing >> 8) * lf) >> 7);           
        ip = (uint32_t)(d >> 8); fr = (uint32_t)d & 255u;
        dl = ctx->m_cho_line[(ctx->m_cho_w - ip) % CHO_LEN]; dl += ((ctx->m_cho_line[(ctx->m_cho_w - ip - 1u) % CHO_LEN] - dl) * (int32_t)fr) >> 8;
        d = base - (((swing >> 8) * lf) >> 7);           
        ip = (uint32_t)(d >> 8); fr = (uint32_t)d & 255u;
        dr = ctx->m_cho_line[(ctx->m_cho_w - ip) % CHO_LEN]; dr += ((ctx->m_cho_line[(ctx->m_cho_w - ip - 1u) % CHO_LEN] - dr) * (int32_t)fr) >> 8;
        ctx->m_cho_fb = dl;
        ctx->m_cho_w++;
        l = (mix[i] + dl) >> 1;
        r = (mix[i] + dr) >> 1;
        l = mulq15(l, 32767 - mulq15(trem, (32767 - lf) >> 1));
        r = mulq15(r, 32767 - mulq15(trem, (32767 + lf) >> 1));
        out[2u * i] += l;
        out[2u * i + 1u] += r;
    }
}



static void fx_drive(CS1Ctx *ctx, int32_t *m, uint32_t n)
{
    uint32_t i;
    int32_t d = ctx->m_patch.drive, g = 256 + d * 16, lv = (int32_t)ctx->m_patch.drive_lv * ctx->m_patch.drive_lv;   
    int32_t comp = 32767 * 64 / (64 + d);          
    if (!d && lv == 4096) return;
    for (i = 0; i < n; i++) {
        int32_t y = d ? mulq15(soft_knee((m[i] * g) >> 8, 14000), comp) : m[i];
        m[i] = soft_knee((y * lv) >> 12, 20000);
    }
}

static void fx_eq(CS1Ctx *ctx, int32_t *st, uint32_t n)
{
    uint32_t i, c;
    int32_t lo = (int32_t)ctx->m_patch.eq_lo - 64, hi = (int32_t)ctx->m_patch.eq_hi - 64, klo, khi;
    if (!lo && !hi) return;
    klo = lo > 0 ? lo * 390 : lo * 96;                
    khi = hi > 0 ? hi * 390 : hi * 96;
    for (i = 0; i < n; i++)
        for (c = 0; c < 2u; c++) {
            int32_t x = st[2u * i + c];
            ctx->m_eq_lo[c] += mulq15r(x - ctx->m_eq_lo[c], 1147);     
            ctx->m_eq_hi[c] += mulq15r(x - ctx->m_eq_hi[c], 8126);     
            st[2u * i + c] = x + ((ctx->m_eq_lo[c] * klo) >> 13) + (((x - ctx->m_eq_hi[c]) * khi) >> 13);
        }
}














                               


#if !defined(DINGHY_HOST)
                             
#endif                    
                   
static inline uint32_t dly_back(CS1Ctx *ctx, uint32_t back) { uint32_t p = ctx->m_dly_w + DLY_LEN - back; return p >= DLY_LEN ? p - DLY_LEN : p; }
static void fx_delay(CS1Ctx *ctx, int32_t *st, uint32_t n)       
{
    uint32_t i, time = ctx->m_patch.dly_sync ? ctx->m_sync_dly : DLY_TIME[ctx->m_patch.dly_time], half = time >> 1;
    int32_t fb = ctx->m_patch.dly_fb * 250, mix = ctx->m_patch.dly_mix * 258, damp = 32767 - ctx->m_patch.dly_damp * 230;
    int32_t tape = ctx->m_patch.dly_tape, drive = 32767 + tape * 258, m16;
    if (tape) {                                     
        int32_t target;
        damp -= tape * 120;
        ctx->m_dly_wow += 68173u * n; ctx->m_dly_flt += 584000u * n;   
        target = ((sine_i(ctx->m_dly_wow) * 40 + sine_i(ctx->m_dly_flt) * 6) >> 15) * tape / 127 * 16;   
        ctx->m_dly_m16_d = (target - ctx->m_dly_m16) / (int32_t)n;
    } else ctx->m_dly_m16 = ctx->m_dly_m16_d = 0;
    if (damp < 4000) damp = 4000;
    if (!mix) {                                     
        for (i = 0; i < n; i++) { ctx->m_dly_line[ctx->m_dly_w] = (int16_t)clamp((st[2u * i] + st[2u * i + 1u]) >> 1, -32767, 32767); if (++ctx->m_dly_w == DLY_LEN) ctx->m_dly_w = 0; }
        return;
    }
    for (i = 0; i < n; i++) {
        int32_t in = (st[2u * i] + st[2u * i + 1u]) >> 1;
        int32_t tap, tap2, back;
        if (tape) {                                 
            uint32_t fr, a, b;
            ctx->m_dly_m16 += ctx->m_dly_m16_d; m16 = ctx->m_dly_m16 + 32 * 16;   
            fr = (uint32_t)m16 & 15u;                    
            back = clamp((int32_t)time + (m16 >> 4) - 32, 2, (int32_t)DLY_LEN - 2);   
            a = dly_back(ctx, (uint32_t)back); b = dly_back(ctx, (uint32_t)back + 1u);
            tap = ctx->m_dly_line[a] + (((ctx->m_dly_line[b] - ctx->m_dly_line[a]) * (int32_t)fr) >> 4);
            if (ctx->m_patch.dly_ping) { back = clamp((int32_t)half + (m16 >> 4) - 32, 2, (int32_t)DLY_LEN - 2); a = dly_back(ctx, (uint32_t)back); b = dly_back(ctx, (uint32_t)back + 1u); tap2 = ctx->m_dly_line[a] + (((ctx->m_dly_line[b] - ctx->m_dly_line[a]) * (int32_t)fr) >> 4); }
            else tap2 = tap;
        } else {
            tap = ctx->m_dly_line[dly_back(ctx, time)];
            tap2 = ctx->m_patch.dly_ping ? ctx->m_dly_line[dly_back(ctx, half)] : tap;
        }
        ctx->m_dly_lp += mulq15r(tap - ctx->m_dly_lp, damp);      
        { int32_t f = mulq15r(ctx->m_dly_lp, fb);
          if (tape) f = softclip(mulq15(f, drive)) - mulq15(softclip(mulq15(f, drive)), tape * 100);   
          if (in + f > 32767 || in + f < -32767) ctx->m_dly_hot++;
          ctx->m_dly_line[ctx->m_dly_w] = (int16_t)clamp(in + f, -32767, 32767); }
        if (++ctx->m_dly_w == DLY_LEN) ctx->m_dly_w = 0;
        st[2u * i] += mulq15(tap, mix);
        st[2u * i + 1u] += mulq15(tap2, mix);
    }
}







static void fx_phaser(CS1Ctx *ctx, int32_t *st, uint32_t n)
{
    uint32_t i, k, c;
    int32_t mix = ctx->m_patch.ph_mix * 258, fb = ctx->m_patch.ph_fb * 180, depth = ctx->m_patch.ph_depth;
    if (!mix) return;
    ctx->m_ph_lfo += LFO_INC[(ctx->m_patch.ph_rate * 3u) >> 2] * (n / CTL);   
    for (c = 0; c < 2u; c++) {
        int32_t lfo = sine_i(ctx->m_ph_lfo + (c ? 0x40000000u : 0u)), idx = 64 + ((lfo * depth) >> 16), a1;
        a1 = PH_A[clamp(idx, 0, 127)];
        ctx->m_ph_a_d[c] = (a1 - ctx->m_ph_a[c]) / (int32_t)n;
    }
    for (i = 0; i < n; i++) {
        for (c = 0; c < 2u; c++) {
            int32_t in = st[2u * i + c], x = clamp(in + mulq15(ctx->m_ph_last[c], fb), -60000, 60000), a = ctx->m_ph_a[c];
            for (k = 0; k < 6u; k++) {               
                int32_t y = clamp(-mulq15(x, a) + ctx->m_ph_x[c][k] + mulq15(ctx->m_ph_y[c][k], a), -60000, 60000);
                ctx->m_ph_x[c][k] = x; ctx->m_ph_y[c][k] = y; x = y;
            }
            ctx->m_ph_last[c] = x;
            ctx->m_ph_a[c] += ctx->m_ph_a_d[c];
            st[2u * i + c] = in + mulq15(x, mix);
        }
    }
}






#define RV_MOD 24                                   








               
   
   





   
                            
   
   
   
                        
#if !defined(DINGHY_HOST) && !defined(DINGHY_WEB)
                             
#define dbg_meter(k, p, n) ((void)0)
#endif




static inline uint32_t wrap_back(CS1Ctx *ctx, uint32_t w, uint32_t len, uint32_t back) { uint32_t p = w + len - back; return p >= len ? p - len : p; }

static inline int32_t mulq15w(CS1Ctx *ctx, int32_t a, int32_t b)
{
    int32_t neg = (a < 0) != (b < 0), ua = a < 0 ? -a : a, ub = b < 0 ? -b : b;
    int32_t r = ((ua >> 8) * ub >> 7) + (((ua & 255) * ub) >> 15);
    return neg ? -r : r;
}
static inline int32_t allpass32(CS1Ctx *ctx, int32_t *z, uint32_t len, uint32_t *w, int32_t x, int32_t g)   
{
    int32_t d = z[*w], v = x + mulq15w(ctx, d, g);
    z[*w] = v;
    if (++*w == len) *w = 0;
    return d - mulq15w(ctx, v, g);
}

static inline int32_t allpass_mod(CS1Ctx *ctx, int32_t *z, uint32_t len, uint32_t *w, int32_t x, int32_t g, uint32_t m16)
{
    uint32_t size = len + 64u, dl = len - RV_MOD + (m16 >> 4), pa = wrap_back(ctx, *w, size, dl), pb = pa ? pa - 1u : size - 1u;
    int32_t a = z[pa], b = z[pb];
    int32_t d = a + (((b - a) >> 4) * (int32_t)(m16 & 15u)), v = x + mulq15w(ctx, d, g);
    z[*w] = v;
    if (++*w == size) *w = 0;
    return d - mulq15w(ctx, v, g);
}

static inline int32_t delay32(CS1Ctx *ctx, int32_t *z, uint32_t len, uint32_t *w, int32_t x)
{
    int32_t d = z[*w];
    z[*w] = x;
    if (++*w == len) *w = 0;
    return d;
}
#define TAP(z, len, w, back) ((z)[wrap_back(ctx, (w), (len), (back))])

static void fx_reverb(CS1Ctx *ctx, const int32_t *st, int32_t *wet, uint32_t n)   
{
    uint32_t i;
    int32_t decay = PLATE_D[ctx->m_patch.rv_size], mix = ctx->m_patch.rv_mix * 258, damp = 32767 - ctx->m_patch.rv_damp * 150;
    int32_t shim = ctx->m_patch.rv_shim * 240;          
    int32_t in_g;
    if (!mix && !shim) { for (i = 0; i < 2u * n; i++) wet[i] = 0; return; }
    

    in_g = clamp((32768 - decay) * 7, 0, 32767);
    shim = mulq15(shim, in_g);                        
    if (shim > 8500) shim = 8500;                     
    ctx->m_rv_lfo[0] += 97391u * n; ctx->m_rv_lfo[1] += 68173u * n;   
    ctx->m_rv_m16[0] = (int32_t)((uint32_t)(sine_i(ctx->m_rv_lfo[0]) + 32768) * (RV_MOD * 2u * 16u) >> 16);   
    ctx->m_rv_m16[1] = (int32_t)((uint32_t)(sine_i(ctx->m_rv_lfo[1]) + 32768) * (RV_MOD * 2u * 16u) >> 16);
    for (i = 0; i < n; i++) {
        int32_t in = mulq15((st[2u * i] + st[2u * i + 1u]) >> 1, in_g), x, tl, tr, l, r;
        uint32_t ml, mr;
        if (shim) {
            ctx->m_sh_lp += (ctx->m_sh_fb - ctx->m_sh_lp) >> 2;               
            in += softclip(mulq15(ctx->m_sh_lp, shim));         
        }
        ctx->m_rv_pre[ctx->m_rv_w & 1023u] = (int16_t)clamp(in, -32767, 32767);
        x = ctx->m_rv_pre[(ctx->m_rv_w - 882u) & 1023u];           
        ctx->m_rv_bw += mulq15r(x - ctx->m_rv_bw, 26000);           
        x = allpass32(ctx, ctx->m_rv_in1, 210u, &ctx->m_rv_wi[0], ctx->m_rv_bw, 24576);   
        x = allpass32(ctx, ctx->m_rv_in2, 158u, &ctx->m_rv_wi[1], x, 24576);
        x = allpass32(ctx, ctx->m_rv_in3, 561u, &ctx->m_rv_wi[2], x, 20480);
        x = allpass32(ctx, ctx->m_rv_in4, 410u, &ctx->m_rv_wi[3], x, 20480);
        x <<= 4;                                     
        
        ml = (uint32_t)ctx->m_rv_m16[0]; mr = (uint32_t)ctx->m_rv_m16[1];
        
        l = TAP(ctx->m_rv_d1r, RV_D1_R, ctx->m_rv_wd1[1], 394u) + TAP(ctx->m_rv_d1r, RV_D1_R, ctx->m_rv_wd1[1], 4401u) - TAP(ctx->m_rv_ap1r, RV_AP1_R, ctx->m_rv_wap1[1], 2831u)
          + TAP(ctx->m_rv_d2r, RV_D2_R, ctx->m_rv_wd2[1], 2954u) - TAP(ctx->m_rv_d1l, RV_D1_L, ctx->m_rv_wd1[0], 2945u) - TAP(ctx->m_rv_ap1l, RV_AP1_L, ctx->m_rv_wap1[0], 277u)
          - TAP(ctx->m_rv_d2l, RV_D2_L, ctx->m_rv_wd2[0], 1578u);
        r = TAP(ctx->m_rv_d1l, RV_D1_L, ctx->m_rv_wd1[0], 522u) + TAP(ctx->m_rv_d1l, RV_D1_L, ctx->m_rv_wd1[0], 5368u) - TAP(ctx->m_rv_ap1l, RV_AP1_L, ctx->m_rv_wap1[0], 1817u)
          + TAP(ctx->m_rv_d2l, RV_D2_L, ctx->m_rv_wd2[0], 3956u) - TAP(ctx->m_rv_d1r, RV_D1_R, ctx->m_rv_wd1[1], 3124u) - TAP(ctx->m_rv_ap1r, RV_AP1_R, ctx->m_rv_wap1[1], 496u)
          - TAP(ctx->m_rv_d2r, RV_D2_R, ctx->m_rv_wd2[1], 179u);
        tl = allpass_mod(ctx, ctx->m_rv_ap0l, RV_AP0_L, &ctx->m_rv_wap0[0], x + ctx->m_rv_fbr, -22938, ml);   
        tr = allpass_mod(ctx, ctx->m_rv_ap0r, RV_AP0_R, &ctx->m_rv_wap0[1], x + ctx->m_rv_fbl, -22938, mr);
        tl = delay32(ctx, ctx->m_rv_d1l, RV_D1_L, &ctx->m_rv_wd1[0], tl);
        tr = delay32(ctx, ctx->m_rv_d1r, RV_D1_R, &ctx->m_rv_wd1[1], tr);
        ctx->m_rv_lpl += mulq15w(ctx, tl - ctx->m_rv_lpl, damp);        
        ctx->m_rv_lpr += mulq15w(ctx, tr - ctx->m_rv_lpr, damp);
        tl = mulq15w(ctx, ctx->m_rv_lpl, decay);
        tr = mulq15w(ctx, ctx->m_rv_lpr, decay);
        tl = allpass32(ctx, ctx->m_rv_ap1l, RV_AP1_L, &ctx->m_rv_wap1[0], tl, 16384);   
        tr = allpass32(ctx, ctx->m_rv_ap1r, RV_AP1_R, &ctx->m_rv_wap1[1], tr, 16384);
        tl = delay32(ctx, ctx->m_rv_d2l, RV_D2_L, &ctx->m_rv_wd2[0], tl);
        tr = delay32(ctx, ctx->m_rv_d2r, RV_D2_R, &ctx->m_rv_wd2[1], tr);
        if (tl > 7000000 || tl < -7000000 || tr > 7000000 || tr < -7000000) ctx->m_rv_hot++;   
        ctx->m_rv_fbl = mulq15w(ctx, tl, decay);                 
        ctx->m_rv_fbr = mulq15w(ctx, tr, decay);
        ctx->m_rv_w++;
        { int32_t l2 = (l * 3 + r) >> 7, r2 = (r * 3 + l) >> 7; l = l2; r = r2; }   
        { int32_t yl = ((l - ctx->m_rv_dcxl) << 6) + ctx->m_rv_dcyl - leak10(ctx->m_rv_dcyl), yr = ((r - ctx->m_rv_dcxr) << 6) + ctx->m_rv_dcyr - leak10(ctx->m_rv_dcyr);   
          ctx->m_rv_dcxl = l; ctx->m_rv_dcyl = yl; l = yl >> 6; ctx->m_rv_dcxr = r; ctx->m_rv_dcyr = yr; r = yr >> 6; }
        l = soft_knee(l, 20000); r = soft_knee(r, 20000);   
        if (shim) {                                  
            int32_t m = (l + r) >> 1, a, b, wa, fr = (int32_t)(ctx->m_sh_ph & 255u);
            uint32_t da = ctx->m_sh_ph >> 8, db = (da + SH_LEN / 2u) & (SH_LEN - 1u);   
            ctx->m_sh_line[ctx->m_sh_w & (SH_LEN - 1u)] = (int16_t)clamp(m, -32767, 32767);
            a = ctx->m_sh_line[(ctx->m_sh_w - da) & (SH_LEN - 1u)]; a += ((ctx->m_sh_line[(ctx->m_sh_w - da - 1u) & (SH_LEN - 1u)] - a) * fr) >> 8;
            b = ctx->m_sh_line[(ctx->m_sh_w - db) & (SH_LEN - 1u)]; b += ((ctx->m_sh_line[(ctx->m_sh_w - db - 1u) & (SH_LEN - 1u)] - b) * fr) >> 8;
            wa = (32767 - sine_i((da << 19) + 0x40000000u)) >> 1;   
            ctx->m_sh_fb = mulq15(a, wa) + mulq15(b, 32767 - wa);
            ctx->m_sh_ph = (ctx->m_sh_ph + (SH_LEN << 8) - SHIFT_INC[ctx->m_patch.rv_shift > 24u ? 24u : ctx->m_patch.rv_shift]) & ((SH_LEN << 8) - 1u);   
            ctx->m_sh_w++;
        }
        wet[2u * i] = mulq15(l, mix);
        wet[2u * i + 1u] = mulq15(r, mix);
    }
}

   





             
         

static void voices_block(CS1Ctx *ctx, int32_t *out, uint32_t n)
{
    uint32_t i;
    int32_t vol = ctx->m_patch.volume * 258;

(void)n;
    block_prepare(ctx);
    voices_render(ctx, 0, 1u, ctx->m_g_mix[0]);
    if (ctx->m_tone_set)
        svf_coef(&ctx->m_tone_c, 135 * 16 - (int32_t)ctx->m_tone_set * 6, 4551);   
    for (i = 0; i < HALF_FRAMES; i++) {
        int32_t x = ctx->m_g_mix[0][i] >> 2, lp, hp;
        if (ctx->m_tone_set) { svf_step(&ctx->m_tone_c, x, &ctx->m_tone_s1, &ctx->m_tone_s2, &lp, &hp); x = lp; }
        { int32_t y = ((x - ctx->m_dc_x) << 6) + ctx->m_dc_y - leak10(ctx->m_dc_y); ctx->m_dc_x = x; ctx->m_dc_y = y; x = y >> 6; }   
#ifndef MASTER_KNEE
#define MASTER_KNEE 16000
#endif
#ifndef DRY_KNEE
#define DRY_KNEE 14000
#endif
        ctx->m_g_mix[0][i] = mulq15(soft_knee(x, DRY_KNEE), vol);   
        ctx->m_g_st[2u * i] = ctx->m_g_st[2u * i + 1u] = 0;
    }
    ring_mod(ctx, ctx->m_g_mix[0], HALF_FRAMES);                
    fx_drive(ctx, ctx->m_g_mix[0], HALF_FRAMES);
    dbg_meter(0, ctx->m_g_mix[0], HALF_FRAMES);
    chorus(ctx, ctx->m_g_mix[0], ctx->m_g_st, HALF_FRAMES);
    dbg_meter(1, ctx->m_g_st, 2u * HALF_FRAMES);
    fx_delay(ctx, ctx->m_g_st, HALF_FRAMES);
    fx_phaser(ctx, ctx->m_g_st, HALF_FRAMES);
    dbg_meter(2, ctx->m_g_st, 2u * HALF_FRAMES);
    fx_reverb(ctx, ctx->m_g_st, ctx->m_rv_wet, HALF_FRAMES);
        for (i = 0; i < 2u * HALF_FRAMES; i++) ctx->m_g_st[i] += ctx->m_rv_wet[i];
    fx_eq(ctx, ctx->m_g_st, HALF_FRAMES);
    dbg_meter(3, ctx->m_g_st, 2u * HALF_FRAMES);
    {
        int32_t pk = 0;
        for (i = 0; i < 2u * HALF_FRAMES; i++) {
            int32_t o = soft_knee(ctx->m_g_st[i], MASTER_KNEE), a = o < 0 ? -o : o;   
            out[i] += o;
            if (a > pk) pk = a;
        }
        ctx->m_out_peak = pk;                              
    }

}



static void voice_take(CS1Ctx *ctx, uint32_t note, uint32_t vel, int32_t uni)   
{
    uint32_t v, pick = 0, best = 0xFFFFFFFFu;
    for (v = 0; v < NV; v++) {                         
        voice_t *w = &ctx->m_voices[v];                       
        uint32_t score = w->note == note && w->gate && w->uni256 == uni ? 0u : w->gate ? 0xC0000000u + w->age : w->active ? 0x80000000u + w->age : w->age;
        if (score < best) { best = score; pick = v; }
    }
    ctx->m_voices[pick].from256 = ctx->m_voices[pick].seen ? (int32_t)ctx->m_voices[pick].note * 256 : ctx->m_last256;   
    ctx->m_voices[pick].uni256 = uni;
    ctx->m_voices[pick].note = (uint8_t)note;
    ctx->m_voices[pick].vel = (uint8_t)(vel > 127u ? 127u : vel);
    ctx->m_voices[pick].age = ++ctx->m_voice_ages;
    ctx->m_voices[pick].at = 0;
    if (!ctx->m_voices[pick].drift_rng) ctx->m_voices[pick].drift_rng = 0x9E3779B9u * (pick + 1u);
    ctx->m_last256 = (int32_t)note * 256;
    ctx->m_voices[pick].gate = 1;
    ctx->m_voices[pick].trig++;                               
}
static void voice_on(CS1Ctx *ctx, uint32_t note, uint32_t vel)
{
    if (note > 127u) return;
    if (ctx->m_patch.unison) {                                
        int32_t d = ((int32_t)ctx->m_patch.unison * 64) / 127;
        voice_take(ctx, note, vel, -d);
        voice_take(ctx, note, vel, d);
    } else
        voice_take(ctx, note, vel, 0);
    ctx->m_rm_trig++;
}
static void voices_pressure(CS1Ctx *ctx, int32_t note, uint32_t at)   
{
    uint32_t v;
    for (v = 0; v < NV; v++)
        if (note < 0 || (ctx->m_voices[v].note == (uint32_t)note && ctx->m_voices[v].gate))
            ctx->m_voices[v].at = (uint8_t)at;
}
static void voice_off(CS1Ctx *ctx, uint32_t note)
{
    uint32_t v;
    for (v = 0; v < NV; v++)
        if (ctx->m_voices[v].note == note && ctx->m_voices[v].gate)
            ctx->m_voices[v].gate = 0;
}
static uint32_t voices_sounding(CS1Ctx *ctx)                  
{
    uint32_t v, m = 0;
    for (v = 0; v < NV; v++)
        if (ctx->m_voices[v].active) m |= 1u << v;
    return m;
}

static const patch_t INIT_PATCH = {                   
    {{FT_8, W_SAW, 0, 0, 40, 0, 0, 127, 110, 0, 0, 127, 0, 64, 64, 0, 40, 40, 20, 60, 127, 50, 0, 0, 0, 0},
     {FT_8, W_SAW, 0, 0, 40, 0, 0, 127, 110, 0, 0, 127, 0, 64, 64, 0, 40, 40, 20, 60, 127, 50, 0, 0, 0, 0}},
    60, LW_SINE, 0, 0, 0, 64, 64, 100,
    64, 0, 0, 0,  0, 0, 0,  0, 64, 0, 10, 60,  CHO_OFF, 30, 60,  40, 60, 0, 40,  70, 50, 0, 1, 40,  0, 80, 50, 0,
    .rv_shift = 12, .mix = 64, .vintage = 30, .kb_bl = 64, .kb_bh = 64, .kb_ll = 64, .kb_lh = 64,   
    .ph_rate = 40, .ph_depth = 64, .ph_fb = 40, .eq_lo = 64, .eq_hi = 64, .drive_lv = 64,
};
static int patch_valid(const patch_t *p)            
{
    const uint8_t *b = (const uint8_t *)p;
    uint32_t i, ch;
    for (i = 0; i < sizeof *p; i++)
        if (b[i] > 127u) return 0;
    for (ch = 0; ch < NCH; ch++)
        if (p->ch[ch].feet > 5u || p->ch[ch].wave > 2u) return 0;
    return p->lfo_wave <= 5u && p->gliss <= 1u && p->cho_mode <= 3u && p->dly_ping <= 1u && p->dly_sync <= 7u && p->lfo_sync <= 5u && p->rv_shift <= 24u;
}
static int owns(CS1Ctx *ctx){return ctx&&pthread_equal(ctx->owner,pthread_self());}
CS1Ctx *cs1_host_create(void){CS1Ctx *ctx=calloc(1,sizeof *ctx);if(ctx){ctx->owner=pthread_self();
ctx->m_aat_on=1;
ctx->m_tone_set=100;
ctx->m_last256=60 * 256;
ctx->m_noise_st=0x12345678u;
}return ctx;}
int cs1_host_initial(CS1Ctx *ctx){if(!owns(ctx)||ctx->configured||!patch_valid(&INIT_PATCH))return -1;ctx->m_patch=INIT_PATCH;ctx->configured=1;return 0;}
int cs1_host_note(CS1Ctx *ctx,unsigned pitch,unsigned velocity){if(!owns(ctx)||!ctx->configured||pitch<1||pitch>127||velocity>127)return -1;if(velocity)voice_on(ctx,pitch,velocity);else voice_off(ctx,pitch);return 0;}
unsigned cs1_host_gates(CS1Ctx *ctx){if(!owns(ctx)||!ctx->configured)return 0;unsigned n=0;for(unsigned i=0;i<NV;i++)if(ctx->m_voices[i].gate)n++;return n;}
int cs1_host_release(CS1Ctx *ctx){if(!owns(ctx)||!ctx->configured)return -1;for(unsigned i=0;i<NV;i++)ctx->m_voices[i].gate=0;return 0;}
int cs1_host_render_native(CS1Ctx *ctx,int32_t *out,unsigned frames){if(!owns(ctx)||!ctx->configured||!out||frames!=HALF_FRAMES)return -1;memset(out,0,frames*2*sizeof *out);voices_block(ctx,out,frames);return 0;}
int cs1_host_destroy(CS1Ctx *ctx){if(!owns(ctx))return -1;free(ctx);return 0;}
size_t cs1_host_size(void){return sizeof(CS1Ctx);}
