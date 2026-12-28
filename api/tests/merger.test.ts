import { describe, expect, it } from 'vitest';
import { mergeQuestions, normalizeQuestionText } from '../src/lib/merger.js';

describe('normalizeQuestionText', () => {
  it('strips English and Hindi question number prefixes and punctuation', () => {
    expect(normalizeQuestionText('Q.12) What is Ohm’s Law?')).toBe('what is ohm s law');
    expect(normalizeQuestionText('प्रश्न 5: विद्युत आवेश का SI मात्रक क्या है?')).toBe('विद्युत आवेश का si मात्रक क्या है');
  });
});

describe('mergeQuestions', () => {
  it('merges exact/near-duplicate questions, sums repeatCount, and combines timestamps and sources', () => {
    const result = mergeQuestions([
      {
        id: 'q1',
        type: 'objective',
        questionText: 'Q1. What is the SI unit of electric charge?',
        options: ['Coulomb', 'Volt', 'Ampere', 'Ohm'],
        correctOption: 'A',
        modelAnswer: '',
        repeatCount: 1,
        timestamps: ['0:10:00'],
        mergedSources: ['vid1'],
        orderIndex: 0,
      },
      {
        id: 'q2',
        type: 'objective',
        questionText: 'Q.25) What is the SI unit of electric charge',
        options: ['Coulomb', 'Volt', 'Ampere', 'Ohm'],
        correctOption: 'A',
        modelAnswer: '1 Coulomb = 1 A·s',
        repeatCount: 1,
        timestamps: ['1:05:12'],
        mergedSources: ['vid2'],
        orderIndex: 1,
      },
    ]);

    expect(result.rawCount).toBe(2);
    expect(result.uniqueCount).toBe(1);
    expect(result.duplicatesMergedCount).toBe(1);
    expect(result.questions[0].repeatCount).toBe(2);
    expect(result.questions[0].timestamps).toEqual(['0:10:00', '1:05:12']);
    expect(result.questions[0].mergedSources).toEqual(['vid1', 'vid2']);
    expect(result.questions[0].modelAnswer).toBe('1 Coulomb = 1 A·s');
  });

  it('DOES NOT collapse numerically distinct questions', () => {
    const result = mergeQuestions([
      {
        id: 'n1',
        type: 'objective',
        questionText: 'Calculate the force acting on a 2 kg mass accelerating at 5 m/s2',
        options: ['10 N', '20 N', '5 N', '2 N'],
        correctOption: 'A',
        modelAnswer: '',
        repeatCount: 1,
        timestamps: ['00:05'],
        mergedSources: ['v1'],
        orderIndex: 0,
      },
      {
        id: 'n2',
        type: 'objective',
        questionText: 'Calculate the force acting on a 4 kg mass accelerating at 5 m/s2',
        options: ['10 N', '20 N', '5 N', '2 N'],
        correctOption: 'B',
        modelAnswer: '',
        repeatCount: 1,
        timestamps: ['00:40'],
        mergedSources: ['v1'],
        orderIndex: 1,
      },
    ]);

    expect(result.uniqueCount).toBe(2);
    expect(result.duplicatesMergedCount).toBe(0);
  });

  it('merges duplicate Hindi Devanagari questions with prefix variance', () => {
    const result = mergeQuestions([
      {
        id: 'h1',
        type: 'objective',
        questionText: 'प्रश्न 1: प्रकाश के परावर्तन के कितने नियम होते हैं?',
        options: ['एक', 'दो', 'तीन', 'चार'],
        correctOption: 'B',
        modelAnswer: '',
        repeatCount: 1,
        timestamps: ['02:15'],
        mergedSources: ['bseb_10'],
        orderIndex: 0,
      },
      {
        id: 'h2',
        type: 'objective',
        questionText: '14. प्रकाश के परावर्तन के कितने नियम होते हैं',
        options: ['एक', 'दो', 'तीन', 'चार'],
        correctOption: 'B',
        modelAnswer: 'आपतन कोण = परावर्तन कोण',
        repeatCount: 1,
        timestamps: ['1:12:00'],
        mergedSources: ['bseb_10'],
        orderIndex: 1,
      },
    ]);

    expect(result.uniqueCount).toBe(1);
    expect(result.questions[0].repeatCount).toBe(2);
  });
});
