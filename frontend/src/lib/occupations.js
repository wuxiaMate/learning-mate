// 회원 직업 목록 (표시 순서 = 배열 순서)
// - code는 백엔드 Occupation enum, DB 제약(ck_users_occupation)과 같은 값
export const OCCUPATIONS = [
  { code: 'UNIVERSITY_STUDENT', label: '대학생' },
  { code: 'EMPLOYEE', label: '직장인' },
  { code: 'JOB_SEEKER', label: '취준생' },
  { code: 'SECONDARY_STUDENT', label: '중·고등학생' },
  { code: 'GRADUATE_STUDENT', label: '대학원생' },
  { code: 'EXAM_RETAKER', label: 'N수생' },
  { code: 'CIVIL_EXAM_PREP', label: '공시생·고시생' },
  { code: 'CAREER_CHANGER', label: '이직 준비' },
  { code: 'PUBLIC_OFFICIAL', label: '공무원·공공기관' },
  { code: 'PROFESSIONAL', label: '전문직' },
  { code: 'SELF_EMPLOYED', label: '자영업' },
  { code: 'FREELANCER', label: '프리랜서' },
  { code: 'SOLDIER', label: '군인' },
  { code: 'HOMEMAKER', label: '주부' },
  { code: 'OTHER', label: '기타' },
]
