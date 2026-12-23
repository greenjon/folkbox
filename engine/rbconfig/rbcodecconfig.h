/*
 * Folkbox: Rockbox's rbcodec configuration with higher output rates allowed.
 *
 * This directory comes before lib/rbcodec/test on the include path, so this
 * file is used instead of Rockbox's rbcodecconfig.h of the same name, which
 * fixes the DSP's output at 44.1 kHz. The only Rockbox sources that use these
 * limits (dsp_sample_io.c, resample.c, crossfeed.c) are compiled again with it
 * and linked ahead of librbcodec.a's copies.
 *
 * Based on Rockbox's lib/rbcodec/test/rbcodecconfig.h,
 * Copyright (C) 2011 Sean Bartell.
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
#include "rbcodecconfig-example.h"

#undef DSP_OUT_MAX_HZ
#define DSP_OUT_MAX_HZ 192000

#include "system.h"
