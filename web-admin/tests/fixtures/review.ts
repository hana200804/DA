import type { ReviewDetail } from '../../src/reviewTypes';

export const reviewSign = {
  id: 'sign-1',
  signTypeCode: 'P.123a',
  signName: 'Cấm rẽ trái',
  location: { lat: 21.03, lng: 105.8 },
  status: 'PENDING',
  suggestion: 'APPROVE',
  confidence: 0.82,
  version: 7,
  codeWeights: { 'P.123a': 1.2, 'P.123b': 0.8 },
  submissions: [
    {
      id: 'submission-1',
      signTypeCode: 'P.123a',
      confidence: 0.9,
      cropUrl: 'https://images.example.test/first.jpg',
    },
    {
      id: 'submission-2',
      signTypeCode: 'P.123b',
      confidence: 0.8,
      cropUrl: 'https://images.example.test/second.jpg',
    },
  ],
  nearbySigns: [],
} satisfies ReviewDetail;
